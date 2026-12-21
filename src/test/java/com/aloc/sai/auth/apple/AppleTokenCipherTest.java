package com.aloc.sai.auth.apple;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppleTokenCipherTest {
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    private final AppleTokenCipher cipher = new AppleTokenCipher(KEY);

    @Test
    void 암호화한_토큰을_복호화하면_원문이_나온다() {
        String encrypted = cipher.encrypt("apple-refresh-token");

        assertThat(encrypted).doesNotContain("apple-refresh-token");
        assertThat(cipher.decrypt(encrypted)).isEqualTo("apple-refresh-token");
    }

    @Test
    void 같은_토큰도_매번_다르게_암호화한다() {
        assertThat(cipher.encrypt("token")).isNotEqualTo(cipher.encrypt("token"));
    }

    @Test
    void 변조된_암호문은_복호화하지_않는다() {
        byte[] bytes = Base64.getDecoder().decode(cipher.encrypt("token"));
        bytes[bytes.length - 1] ^= 1;

        assertThatThrownBy(() -> cipher.decrypt(Base64.getEncoder().encodeToString(bytes)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 키가_32바이트가_아니면_시작하지_않는다() {
        assertThatThrownBy(() -> new AppleTokenCipher(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class);
    }
}
