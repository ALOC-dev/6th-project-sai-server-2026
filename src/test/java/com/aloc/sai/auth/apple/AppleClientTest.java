package com.aloc.sai.auth.apple;

import com.aloc.sai.common.exception.ApiException;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AppleClientTest {
    private static final String KEYS_URI = "https://appleid.apple.com/auth/keys";
    private static final String TOKEN_URI = "https://appleid.apple.com/auth/token";
    private static final String REVOKE_URI = "https://appleid.apple.com/auth/revoke";
    private static final String CLIENT_ID = "com.aloc.sai";
    private static final String ISSUER = "https://appleid.apple.com";
    private static final String KID = "apple-kid-1";

    private static final KeyPair APPLE_KEY = generate("RSA");
    private static final KeyPair OTHER_KEY = generate("RSA");
    private static final KeyPair CLIENT_SECRET_KEY = generate("EC");

    private MockRestServiceServer server;
    private AppleClient appleClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        String pem = "-----BEGIN PRIVATE KEY-----\\n"
                + Base64.getEncoder().encodeToString(CLIENT_SECRET_KEY.getPrivate().getEncoded())
                + "\\n-----END PRIVATE KEY-----";
        appleClient = new AppleClient(builder, KEYS_URI, TOKEN_URI, REVOKE_URI,
                CLIENT_ID, "TEAM123456", "KEY1234567", pem);
    }

    @Test
    void 유효한_토큰이면_sub를_돌려준다() {
        expectKeys(ExpectedCount.once());

        AppleIdentity identity = appleClient.verify(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, future()));

        assertThat(identity.sub()).isEqualTo("apple-sub");
        server.verify();
    }

    @Test
    void 공개키는_캐시해_다시_조회하지_않는다() {
        expectKeys(ExpectedCount.once());

        appleClient.verify(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, future()));
        appleClient.verify(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, future()));

        server.verify();
    }

    @Test
    void 만료된_토큰이면_401() {
        expectKeys(ExpectedCount.once());

        assertUnauthorized(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, Instant.now().minusSeconds(60)));
    }

    @Test
    void 다른_앱의_토큰이면_401() {
        expectKeys(ExpectedCount.once());

        assertUnauthorized(token(KID, APPLE_KEY, ISSUER, "com.other.app", future()));
    }

    @Test
    void 발급자가_애플이_아니면_401() {
        expectKeys(ExpectedCount.once());

        assertUnauthorized(token(KID, APPLE_KEY, "https://evil.example.com", CLIENT_ID, future()));
    }

    @Test
    void 애플_키로_서명하지_않은_토큰이면_401() {
        expectKeys(ExpectedCount.once());

        assertUnauthorized(token(KID, OTHER_KEY, ISSUER, CLIENT_ID, future()));
    }

    @Test
    void 공개키_목록에_없는_kid면_다시_조회한_뒤_401() {
        expectKeys(ExpectedCount.once());

        assertUnauthorized(token("unknown-kid", APPLE_KEY, ISSUER, CLIENT_ID, future()));
        server.verify();
    }

    @Test
    void 형식이_잘못된_토큰이면_401() {
        assertUnauthorized("not-a-jwt");
    }

    @Test
    void 애플_공개키_서버_오류면_502() {
        server.expect(requestTo(KEYS_URI)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> appleClient.verify(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, future())))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void 인가_코드를_교환하면_refresh_token과_sub를_돌려준다() {
        server.expect(requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "client_id", CLIENT_ID, "code", "auth-code", "grant_type", "authorization_code")))
                .andRespond(withSuccess("""
                        {"refresh_token": "apple-refresh", "id_token": "%s"}"""
                        .formatted(token(KID, APPLE_KEY, ISSUER, CLIENT_ID, future())), MediaType.APPLICATION_JSON));
        expectKeys(ExpectedCount.once());

        AppleTokens tokens = appleClient.exchange("auth-code");

        assertThat(tokens.refreshToken()).isEqualTo("apple-refresh");
        assertThat(tokens.sub()).isEqualTo("apple-sub");
    }

    @Test
    void 만료되거나_사용한_인가_코드면_401() {
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON).body("{\"error\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> appleClient.exchange("used-code"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void 인가_코드_교환_중_애플_서버_오류면_502() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> appleClient.exchange("auth-code"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void revoke는_refresh_token을_보낸다() {
        server.expect(requestTo(REVOKE_URI))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "token", "apple-refresh", "token_type_hint", "refresh_token")))
                .andRespond(withSuccess());

        appleClient.revoke("apple-refresh");

        server.verify();
    }

    @Test
    void PEM_형식인데_잘못된_private_key면_기동할_때_실패한다() {
        assertThatThrownBy(() -> new AppleClient(RestClient.builder(), KEYS_URI, TOKEN_URI, REVOKE_URI,
                CLIENT_ID, "TEAM123456", "KEY1234567",
                "-----BEGIN PRIVATE KEY-----\\nbm90LWEta2V5\\n-----END PRIVATE KEY-----"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 키_발급_전_임시값이면_기동은_된다() {
        new AppleClient(RestClient.builder(), KEYS_URI, TOKEN_URI, REVOKE_URI,
                CLIENT_ID, "TEAM123456", "KEY1234567", "dummy");
    }

    private void assertUnauthorized(String identityToken) {
        assertThatThrownBy(() -> appleClient.verify(identityToken))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private void expectKeys(ExpectedCount count) {
        RSAPublicKey key = (RSAPublicKey) APPLE_KEY.getPublic();
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        server.expect(count, requestTo(KEYS_URI)).andRespond(withSuccess("""
                {"keys": [{"kty": "RSA", "kid": "%s", "use": "sig", "alg": "RS256", "n": "%s", "e": "%s"}]}"""
                .formatted(KID,
                        encoder.encodeToString(unsigned(key.getModulus().toByteArray())),
                        encoder.encodeToString(unsigned(key.getPublicExponent().toByteArray()))),
                MediaType.APPLICATION_JSON));
    }

    private static byte[] unsigned(byte[] bytes) {
        return bytes[0] == 0 ? java.util.Arrays.copyOfRange(bytes, 1, bytes.length) : bytes;
    }

    private static String token(String kid, KeyPair key, String issuer, String audience, Instant expiresAt) {
        return Jwts.builder()
                .header().keyId(kid).and()
                .issuer(issuer)
                .audience().add(audience).and()
                .subject("apple-sub")
                .issuedAt(Date.from(expiresAt.minusSeconds(600)))
                .expiration(Date.from(expiresAt))
                .signWith(key.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    private static Instant future() {
        return Instant.now().plusSeconds(600);
    }

    private static KeyPair generate(String algorithm) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(algorithm);
            generator.initialize("RSA".equals(algorithm) ? 2048 : 256);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
