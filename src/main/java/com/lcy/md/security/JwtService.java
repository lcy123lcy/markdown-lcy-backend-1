package com.lcy.md.security;

import com.lcy.md.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * HS256 令牌签发/解析，与 Node 的 {@code jsonwebtoken} **逐字节互通**。
 *
 * <p>为什么不用 jjwt：jjwt 0.12 在签名与验证时都会强制密钥长度 ≥ 256 bit，而 Node 侧直接拿
 * {@code JWT_SECRET} 的原始字节（默认值 {@code dev-secret-change-in-production} 只有 248 bit）做 HMAC。
 * 只要用 {@code Keys.hmacShaKeyFor} 或 {@code SecretKeySpec} 都会在 {@code signWith}/{@code verifyWith}
 * 阶段抛 {@code WeakKeyException}，两边就不可能互认。因此这里按 RFC 7518 直接实现 HS256：
 * base64url(header).base64url(payload).base64url(HMAC-SHA256(前者, 原始密钥字节))。
 *
 * <p>交换前提：同一 {@code JWT_SECRET}、HS256、claims 含 {@code sub/username/role/iat/exp}。
 */
@Service
public class JwtService {

    private static final String HMAC = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final ObjectMapper json = new JsonMapper();
    private final SecretKeySpec key;
    private final Duration accessTtl;

    public JwtService(AppProperties properties) {
        byte[] raw = properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        this.key = new SecretKeySpec(raw, HMAC);
        this.accessTtl = properties.getJwt().accessTtl();
    }

    public String issue(String userId, String username, String role) {
        long issuedAt = Instant.now().getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", userId);
        claims.put("username", username);
        claims.put("role", role);
        claims.put("iat", issuedAt);
        claims.put("exp", issuedAt + accessTtl.toSeconds());
        String signingInput = encode(HEADER_JSON) + "." + encode(json.writeValueAsString(claims));
        return signingInput + "." + ENCODER.encodeToString(hmac(signingInput));
    }

    /** access token 的有效期（秒），用于响应里的 {@code expiresIn}。 */
    public long accessTtlSeconds() {
        return accessTtl.toSeconds();
    }

    /**
     * 校验算法、签名与过期时间并取出身份。
     *
     * @throws TokenException 格式错误、算法不符、签名不匹配、已过期或缺少必要声明
     */
    public AuthPrincipal parse(String token) {
        if (token == null) {
            throw new TokenException("令牌为空");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new TokenException("令牌格式不正确");
        }

        Map<String, Object> header = readSegment(parts[0]);
        if (!"HS256".equals(text(header.get("alg")))) {
            throw new TokenException("不支持的签名算法");
        }

        String signingInput = parts[0] + "." + parts[1];
        if (!MessageDigest.isEqual(hmac(signingInput), decodeSegment(parts[2]))) {
            throw new TokenException("令牌签名校验失败");
        }

        Map<String, Object> claims = readSegment(parts[1]);
        Object exp = claims.get("exp");
        if (!(exp instanceof Number seconds)) {
            throw new TokenException("令牌缺少 exp 声明");
        }
        if (Instant.now().getEpochSecond() >= seconds.longValue()) {
            throw new TokenException("令牌已过期");
        }

        String id = text(claims.get("sub"));
        String username = text(claims.get("username"));
        String role = text(claims.get("role"));
        if (id == null || username == null || role == null) {
            throw new TokenException("令牌缺少必要声明");
        }
        return new AuthPrincipal(id, username, role);
    }

    private String encode(String text) {
        return ENCODER.encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] decodeSegment(String segment) {
        try {
            return DECODER.decode(segment);
        } catch (IllegalArgumentException ex) {
            throw new TokenException("令牌签名无法解码", ex);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readSegment(String segment) {
        try {
            String decoded = new String(DECODER.decode(segment), StandardCharsets.UTF_8);
            return json.readValue(decoded, Map.class);
        } catch (IllegalArgumentException | JacksonException ex) {
            throw new TokenException("令牌内容无法解析", ex);
        }
    }

    private byte[] hmac(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(key);
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 不可用", ex);
        }
    }

    private static String text(Object value) {
        return value instanceof String string && !string.isBlank() ? string : null;
    }
}