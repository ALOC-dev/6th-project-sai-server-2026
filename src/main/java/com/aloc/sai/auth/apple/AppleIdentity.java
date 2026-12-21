package com.aloc.sai.auth.apple;

// 검증을 통과한 애플 identityToken에서 꺼낸 사용자 식별자(sub)다.
public record AppleIdentity(String sub) {
}
