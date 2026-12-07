package com.lcy.md.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lcy.md.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "dev-secret-change-in-production";

    private static AppProperties properties(String accessTtl) {
        AppProperties properties = new AppProperties();
        properties.getJwt().setSecret(SECRET);
        properties.getJwt().setAccessTokenTtl(accessTtl);
        return properties;
    }

    @Test
    void issuesNodeCompatibleClaims() {
        JwtService service = new JwtService(properties("15m"));

        AuthPrincipal principal = service.parse(service.issue("u1", "alice", "ADMIN"));

        assertThat(principal.id()).isEqualTo("u1");
        assertThat(principal.username()).isEqualTo("alice");
        assertThat(principal.role()).isEqualTo("ADMIN");
        assertThat(service.accessTtlSeconds()).isEqualTo(900);
    }

    /** 用 Node 的算法（原始 UTF-8 密钥字节做 HMAC-SHA256）手工签一个令牌，Java 侧必须能验过。 */
    @Test
    void acceptsTokenSignedTheWayNodeDoes() throws Exception {
        JwtService service = new JwtService(properties("15m"));
        String token = signLikeNode(
                "{\"sub\":\"u9\",\"username\":\"node-user\",\"role\":\"USER\",\"iat\":"
                        + Instant.now().getEpochSecond()
                        + ",\"exp\":"
                        + (Instant.now().getEpochSecond() + 600)
                        + "}");

        AuthPrincipal principal = service.parse(token);

        assertThat(principal.id()).isEqualTo("u9");
        assertThat(principal.username()).isEqualTo("node-user");
        assertThat(principal.role()).isEqualTo("USER");
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        JwtService service = new JwtService(properties("15m"));
        String token = signLikeNodeWithSecret(
                "{\"sub\":\"u1\",\"username\":\"alice\",\"role\":\"USER\",\"exp\":"
                        + (Instant.now().getEpochSecond() + 600)
                        + "}",
                "another-secret");

        assertThatThrownBy(() -> service.parse(token)).isInstanceOf(TokenException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtService service = new JwtService(properties("15m"));
        String token = service.issue("u1", "alice", "USER");

        String tampered = token.substring(0, token.lastIndexOf('.') + 1) + "AAAA";

        assertThatThrownBy(() -> service.parse(tampered)).isInstanceOf(TokenException.class);
    }

    @Test
    void rejectsExpiredToken() {
        JwtService service = new JwtService(properties("0s"));
        String token = service.issue("u1", "alice", "USER");

        assertThatThrownBy(() -> service.parse(token))
                .isInstanceOfSatisfying(TokenException.class,
                        ex -> assertThat(ex.getMessage()).contains("过期"));
    }

    private static String signLikeNode(String payloadJson) {
        return signLikeNodeWithSecret(payloadJson, SECRET);
    }

    private static String signLikeNodeWithSecret(String payloadJson, String secret) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString(
                "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] signature = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            return signingInput + "." + encoder.encodeToString(signature);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}