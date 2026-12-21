package com.aloc.sai.auth;

import com.aloc.sai.auth.apple.AppleClient;
import com.aloc.sai.auth.apple.AppleIdentity;
import com.aloc.sai.auth.apple.AppleTokenCipher;
import com.aloc.sai.auth.apple.AppleTokens;
import com.aloc.sai.common.exception.ApiException;
import com.aloc.sai.security.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.aloc.sai.user.AuthProvider;
import com.aloc.sai.user.User;
import com.aloc.sai.user.UserRepository;
import com.aloc.sai.user.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppleLoginTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private AppleTokenCipher appleTokenCipher;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private AppleClient appleClient;

    @MockitoSpyBean
    private UserService userService;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        given(appleClient.verify("id-token")).willReturn(new AppleIdentity("apple-sub"));
        given(appleClient.exchange("code-1")).willReturn(new AppleTokens("apple-refresh-1", "apple-sub"));
        given(appleClient.exchange("code-2")).willReturn(new AppleTokens("apple-refresh-2", "apple-sub"));
    }

    @Test
    void 최초_로그인이면_가입하고_카카오와_같은_형태의_토큰을_발급한다() throws Exception {
        login("id-token", "code-1", "지윤")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.isNewUser").value(true))
                .andExpect(jsonPath("$.profileCompleted").value(false))
                .andExpect(jsonPath("$.user.userId").isNumber())
                .andExpect(jsonPath("$.user.nickname").value(matchesPattern("지윤\\d{4}")));

        User user = appleUser();
        assertThat(user.getProvider()).isEqualTo(AuthProvider.APPLE);
        assertThat(user.getAppleRefreshToken()).doesNotContain("apple-refresh-1");
        assertThat(appleTokenCipher.decrypt(user.getAppleRefreshToken())).isEqualTo("apple-refresh-1");
        assertThat(refreshTokenRepository.count()).isEqualTo(1);
    }

    @Test
    void 신규_가입이면_애플_토큰을_사용자와_한_번에_저장한다() throws Exception {
        login("id-token", "code-1", null).andExpect(status().isOk());

        verify(userService, never()).replaceAppleRefreshToken(org.mockito.ArgumentMatchers.anyLong(), anyString());
        assertThat(appleTokenCipher.decrypt(appleUser().getAppleRefreshToken())).isEqualTo("apple-refresh-1");
    }

    @Test
    void 이름이_없으면_기본_닉네임으로_가입한다() throws Exception {
        login("id-token", "code-1", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.nickname").value(matchesPattern("사이\\d{4}")));
    }

    @Test
    void 기존_회원이면_다시_가입시키지_않고_애플_토큰만_바꾼다() throws Exception {
        String first = login("id-token", "code-1", "지윤").andReturn().getResponse().getContentAsString();

        login("id-token", "code-2", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isNewUser").value(false))
                .andExpect(jsonPath("$.user.userId").value((Integer) JsonPath.read(first, "$.user.userId")));

        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(appleTokenCipher.decrypt(appleUser().getAppleRefreshToken())).isEqualTo("apple-refresh-2");
    }

    @Test
    void 인가_코드의_사용자가_identityToken과_다르면_401이고_가입하지_않는다() throws Exception {
        given(appleClient.exchange("other-code")).willReturn(new AppleTokens("apple-refresh", "other-sub"));

        login("id-token", "other-code", null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("유효하지 않은 애플 토큰입니다."));

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void identityToken_검증에_실패하면_401이고_인가_코드를_교환하지_않는다() throws Exception {
        given(appleClient.verify("bad-token"))
                .willThrow(new ApiException(HttpStatus.UNAUTHORIZED, "유효하지 않은 애플 토큰입니다."));

        login("bad-token", "code-1", null).andExpect(status().isUnauthorized());

        verify(appleClient, never()).exchange(anyString());
        assertThat(userRepository.count()).isZero();
    }

    @Test
    void 애플_서버_오류로_인가_코드를_교환하지_못하면_502이고_가입하지_않는다() throws Exception {
        given(appleClient.exchange("code-1"))
                .willThrow(new ApiException(HttpStatus.BAD_GATEWAY, "애플 로그인 정보를 가져오지 못했습니다."));

        login("id-token", "code-1", null).andExpect(status().isBadGateway());

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void 필수값이_없으면_400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/apple")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identityToken\":\"id-token\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("authorizationCode는 필수입니다."));
    }

    @Test
    void 애플_사용자가_탈퇴하면_연결을_지우고_커밋_후_애플_토큰을_revoke한다() throws Exception {
        String response = login("id-token", "code-1", "지윤").andReturn().getResponse().getContentAsString();

        withdraw(JsonPath.read(response, "$.accessToken")).andExpect(status().isNoContent());

        assertThat(userRepository.count()).isZero();
        verify(appleClient).revoke("apple-refresh-1");
    }

    @Test
    void 애플_revoke가_실패해도_탈퇴는_성공한다() throws Exception {
        willThrow(new IllegalStateException("apple down")).given(appleClient).revoke(anyString());
        String response = login("id-token", "code-1", "지윤").andReturn().getResponse().getContentAsString();

        withdraw(JsonPath.read(response, "$.accessToken")).andExpect(status().isNoContent());

        assertThat(userRepository.count()).isZero();
    }

    @Test
    void 카카오_사용자가_탈퇴하면_애플_revoke를_호출하지_않는다() throws Exception {
        User kakaoUser = userRepository.save(new User(1L, "카카오", null, "KAKAO001"));

        withdraw(jwtTokenProvider.createToken(kakaoUser.getUserId())).andExpect(status().isNoContent());

        verify(appleClient, never()).revoke(anyString());
    }

    @Test
    void 카카오와_애플의_식별자가_같아도_다른_사용자다() throws Exception {
        given(appleClient.verify("id-token-1")).willReturn(new AppleIdentity("1"));
        given(appleClient.exchange("code-3")).willReturn(new AppleTokens("apple-refresh-3", "1"));
        userRepository.save(new User(1L, "카카오", null, "KAKAO001"));

        login("id-token-1", "code-3", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isNewUser").value(true));

        assertThat(userRepository.count()).isEqualTo(2);
    }

    private User appleUser() {
        return userRepository.findByProviderAndProviderId(AuthProvider.APPLE, "apple-sub").orElseThrow();
    }

    private ResultActions login(String identityToken, String authorizationCode, String fullName) throws Exception {
        String body = fullName == null
                ? "{\"identityToken\":\"%s\",\"authorizationCode\":\"%s\"}".formatted(identityToken, authorizationCode)
                : "{\"identityToken\":\"%s\",\"authorizationCode\":\"%s\",\"fullName\":\"%s\"}"
                        .formatted(identityToken, authorizationCode, fullName);
        return mockMvc.perform(post("/api/v1/auth/apple")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions withdraw(String accessToken) throws Exception {
        return mockMvc.perform(delete("/api/v1/users/me")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmation\":\"DELETE\"}"));
    }
}
