package com.aloc.sai.auth.apple;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

// 탈퇴가 커밋된 뒤 애플 연동을 해제한다. 애플 장애로 실패해도 탈퇴를 되돌리지 않도록 예외를 밖으로 던지지 않는다.
@Slf4j
@Component
@RequiredArgsConstructor
public class AppleTokenRevoker {
    private final AppleClient appleClient;
    private final AppleTokenCipher appleTokenCipher;

    public void revokeQuietly(Long userId, String encryptedAppleRefreshToken) {
        try {
            appleClient.revoke(appleTokenCipher.decrypt(encryptedAppleRefreshToken));
        } catch (RuntimeException e) {
            log.warn("탈퇴한 사용자의 애플 토큰 revoke에 실패했습니다. userId={}", userId, e);
        }
    }
}
