package com.aloc.sai.auth;

import com.aloc.sai.auth.apple.AppleClient;
import com.aloc.sai.auth.apple.AppleIdentity;
import com.aloc.sai.auth.apple.AppleTokenCipher;
import com.aloc.sai.auth.apple.AppleTokens;
import com.aloc.sai.auth.dto.AppleLoginRequest;
import com.aloc.sai.auth.dto.KakaoLoginResponse;
import com.aloc.sai.auth.dto.TokenRefreshResponse;
import com.aloc.sai.auth.kakao.KakaoClient;
import com.aloc.sai.auth.kakao.KakaoUserInfo;
import com.aloc.sai.common.exception.ApiException;
import com.aloc.sai.notification.UserDeviceService;
import com.aloc.sai.security.JwtTokenProvider;
import com.aloc.sai.user.AuthProvider;
import com.aloc.sai.user.User;
import com.aloc.sai.user.UserRepository;
import com.aloc.sai.user.UserService;
import com.aloc.sai.user.dto.SocialUserResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final KakaoClient kakaoClient;
    private final UserRepository userRepository;
    private final UserService userService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserDeviceService userDeviceService;
    private final AppleClient appleClient;
    private final AppleTokenCipher appleTokenCipher;

    public KakaoLoginResponse loginWithKakao(String kakaoAccessToken) {
        KakaoUserInfo kakaoUser = kakaoClient.getUserInfo(kakaoAccessToken);
        SocialUserResult result = userService.findOrRegisterKakaoUser(
                kakaoUser.kakaoId(), kakaoUser.nickname(), kakaoUser.profileImageUrl());

        return issueTokens(result.user(), result.newUser());
    }

    // 애플 API 호출(토큰 검증·인가 코드 교환)은 DB 커넥션을 잡지 않도록 트랜잭션 밖에서 먼저 한다.
    // 인가 코드 교환에 실패하면 로그인도 실패시켜, 모든 애플 사용자에게 탈퇴 때 revoke할 토큰이 있도록 한다.
    public KakaoLoginResponse loginWithApple(AppleLoginRequest request) {
        AppleIdentity identity = appleClient.verify(request.identityToken());
        AppleTokens appleTokens = appleClient.exchange(request.authorizationCode());
        if (!identity.sub().equals(appleTokens.sub())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "유효하지 않은 애플 토큰입니다.");
        }

        String encryptedAppleRefreshToken = appleTokenCipher.encrypt(appleTokens.refreshToken());
        SocialUserResult result = userService.findOrRegisterSocialUser(
                AuthProvider.APPLE, identity.sub(), request.fullName(), null, encryptedAppleRefreshToken);
        // 신규 가입이면 이미 함께 저장됐다. 기존 회원은 새로 받은 토큰으로 바꾼다.
        if (!result.newUser()) {
            userService.replaceAppleRefreshToken(result.user().getUserId(), encryptedAppleRefreshToken);
        }

        return issueTokens(result.user(), result.newUser());
    }

    @Transactional
    public TokenRefreshResponse refresh(String refreshToken) {
        if (!jwtTokenProvider.validateToken(refreshToken)
                || !"refresh".equals(jwtTokenProvider.getTokenType(refreshToken))
                || refreshTokenRepository.deleteByTokenHash(hash(refreshToken)) == 0) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "만료되었거나 폐기된 리프레시 토큰입니다.");
        }

        Long userId = jwtTokenProvider.getUserId(refreshToken);
        String newRefreshToken = saveNewRefreshToken(userRepository.getReferenceById(userId));

        return new TokenRefreshResponse(jwtTokenProvider.createToken(userId), newRefreshToken);
    }

    // pushToken을 보내면 이 기기로 더 이상 푸시가 가지 않도록 기기 등록도 해제한다.
    @Transactional
    public void logout(Long userId, String refreshToken, String pushToken) {
        refreshTokenRepository.deleteByTokenHashAndUserId(hash(refreshToken), userId);
        if (pushToken != null && !pushToken.isBlank()) {
            userDeviceService.unregister(userId, pushToken);
        }
    }

    private KakaoLoginResponse issueTokens(User user, boolean isNewUser) {
        String accessToken = jwtTokenProvider.createToken(user.getUserId());
        String refreshToken = saveNewRefreshToken(user);

        return KakaoLoginResponse.of(accessToken, refreshToken, isNewUser, user);
    }

    private String saveNewRefreshToken(User user) {
        String refreshToken = jwtTokenProvider.createRefreshToken(user.getUserId());

        refreshTokenRepository.save(new RefreshToken(
                user, hash(refreshToken), jwtTokenProvider.getExpiresAt(refreshToken)));

        return refreshToken;
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
