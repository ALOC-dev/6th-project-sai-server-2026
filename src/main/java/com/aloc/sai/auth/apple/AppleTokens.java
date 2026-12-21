package com.aloc.sai.auth.apple;

// 인가 코드를 교환해 받은 애플 refresh token과, 함께 온 id_token의 sub다.
public record AppleTokens(String refreshToken, String sub) {
}
