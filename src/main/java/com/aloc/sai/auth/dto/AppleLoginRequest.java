package com.aloc.sai.auth.dto;

import jakarta.validation.constraints.NotBlank;

// fullName은 애플이 첫 로그인 때만 클라이언트에 주므로 선택값이다.
public record AppleLoginRequest(
        @NotBlank(message = "identityToken은 필수입니다.")
        String identityToken,
        @NotBlank(message = "authorizationCode는 필수입니다.")
        String authorizationCode,
        String fullName
) {
}
