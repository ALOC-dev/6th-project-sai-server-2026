package com.aloc.sai.auth.apple;

import com.aloc.sai.common.exception.ApiException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigInteger;
import java.security.Key;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class AppleClient {
    private static final String ISSUER = "https://appleid.apple.com";
    private static final long CLIENT_SECRET_VALIDITY_SECONDS = 5 * 60;

    private final RestClient restClient;
    private final String keysUri;
    private final String tokenUri;
    private final String revokeUri;
    private final String clientId;
    private final String teamId;
    private final String keyId;
    private final String privateKeyPem;
    private final Map<String, PublicKey> publicKeys = new ConcurrentHashMap<>();

    public AppleClient(
            RestClient.Builder restClientBuilder,
            @Value("${apple.keys-uri}") String keysUri,
            @Value("${apple.token-uri}") String tokenUri,
            @Value("${apple.revoke-uri}") String revokeUri,
            @Value("${apple.client-id}") String clientId,
            @Value("${apple.team-id}") String teamId,
            @Value("${apple.key-id}") String keyId,
            @Value("${apple.private-key}") String privateKeyPem
    ) {
        this.restClient = restClientBuilder.build();
        this.keysUri = keysUri;
        this.tokenUri = tokenUri;
        this.revokeUri = revokeUri;
        this.clientId = clientId;
        this.teamId = teamId;
        this.keyId = keyId;
        this.privateKeyPem = privateKeyPem;
        // 실제 .p8 키가 들어왔으면 기동 시 한 번 파싱해, 잘못된 키를 첫 로그인·탈퇴 전에 알 수 있게 한다.
        // 키 발급 전 로컬·테스트용 임시값(PEM 형식이 아닌 값)은 건너뛴다.
        if (privateKeyPem.contains("BEGIN PRIVATE KEY")) {
            privateKey();
        }
    }

    // 서명(애플 공개키)·iss·aud(우리 앱)·exp를 검증한다.
    public AppleIdentity verify(String identityToken) {
        try {
            Claims claims = Jwts.parser()
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(JwsHeader header) {
                            return findPublicKey(header.getKeyId());
                        }
                    })
                    .requireIssuer(ISSUER)
                    .requireAudience(clientId)
                    .build()
                    .parseSignedClaims(identityToken)
                    .getPayload();
            if (claims.getSubject() == null || claims.getSubject().isBlank()) {
                throw invalidToken(null);
            }
            return new AppleIdentity(claims.getSubject());
        } catch (ApiException e) {
            throw e;
        } catch (JwtException | IllegalArgumentException e) {
            throw invalidToken(e);
        }
    }

    // 인가 코드를 애플 refresh token으로 교환한다. 탈퇴 때 revoke하려면 이 토큰이 필요하다.
    public AppleTokens exchange(String authorizationCode) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", createClientSecret());
        form.add("code", authorizationCode);
        form.add("grant_type", "authorization_code");
        try {
            AppleTokenResponse response = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(AppleTokenResponse.class);
            if (response == null || response.refreshToken() == null || response.idToken() == null) {
                throw appleRequestFailed(null);
            }
            return new AppleTokens(response.refreshToken(), verify(response.idToken()).sub());
        } catch (RestClientResponseException e) {
            // 만료·이미 사용한 코드(invalid_grant)는 클라이언트가 다시 로그인해야 하는 경우다.
            if (e.getStatusCode().isSameCodeAs(HttpStatus.BAD_REQUEST)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "유효하지 않은 애플 인가 코드입니다.", e);
            }
            throw appleRequestFailed(e);
        } catch (RestClientException e) {
            throw appleRequestFailed(e);
        }
    }

    public void revoke(String appleRefreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", createClientSecret());
        form.add("token", appleRefreshToken);
        form.add("token_type_hint", "refresh_token");
        restClient.post()
                .uri(revokeUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }

    // 애플이 키를 교체하면 처음 보는 kid가 오므로, 그때만 공개키 목록을 다시 받는다.
    private PublicKey findPublicKey(String kid) {
        if (kid == null) {
            throw invalidToken(null);
        }
        PublicKey key = publicKeys.get(kid);
        if (key != null) {
            return key;
        }
        synchronized (this) {
            if (!publicKeys.containsKey(kid)) {
                refreshPublicKeys();
            }
        }
        key = publicKeys.get(kid);
        if (key == null) {
            throw invalidToken(null);
        }
        return key;
    }

    private void refreshPublicKeys() {
        AppleKeysResponse response;
        try {
            response = restClient.get().uri(keysUri).retrieve().body(AppleKeysResponse.class);
        } catch (RestClientException e) {
            throw appleRequestFailed(e);
        }
        if (response == null || response.keys() == null) {
            throw appleRequestFailed(null);
        }
        for (AppleKey key : response.keys()) {
            publicKeys.put(key.kid(), toRsaPublicKey(key));
        }
    }

    private PublicKey toRsaPublicKey(AppleKey key) {
        try {
            BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode(key.n()));
            BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode(key.e()));
            return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(modulus, exponent));
        } catch (Exception e) {
            throw appleRequestFailed(e);
        }
    }

    // 애플 API 호출에 쓰는 client_secret은 .p8 키로 서명한 ES256 JWT다.
    private String createClientSecret() {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId(keyId).and()
                .issuer(teamId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(CLIENT_SECRET_VALIDITY_SECONDS)))
                .audience().add(ISSUER).and()
                .subject(clientId)
                .signWith(privateKey(), Jwts.SIG.ES256)
                .compact();
    }

    private PrivateKey privateKey() {
        try {
            String base64 = privateKeyPem.replace("\\n", "\n")
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] der = Base64.getDecoder().decode(base64);
            return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("애플 private key 설정이 올바르지 않습니다.", e);
        }
    }

    private ApiException invalidToken(Exception e) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "유효하지 않은 애플 토큰입니다.", e);
    }

    private ApiException appleRequestFailed(Exception e) {
        return new ApiException(HttpStatus.BAD_GATEWAY, "애플 로그인 정보를 가져오지 못했습니다.", e);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AppleKeysResponse(List<AppleKey> keys) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AppleKey(String kid, String n, String e) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AppleTokenResponse(
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("id_token") String idToken
    ) {
    }
}
