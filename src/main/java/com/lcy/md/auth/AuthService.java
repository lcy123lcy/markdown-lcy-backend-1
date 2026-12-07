package com.lcy.md.auth;

import com.lcy.md.common.ApiErrors;
import com.lcy.md.common.ApiException;
import com.lcy.md.common.Times;
import com.lcy.md.config.AppProperties;
import com.lcy.md.security.JwtService;
import com.lcy.md.user.UserMapper;
import com.lcy.md.user.UserRow;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证用例。语义与 NestJS 的 {@code AuthService} 一一对应：
 * 注册即登录、refresh 轮换（旧 token 立即删除）、登出幂等。
 */
@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String DEFAULT_ROLE = "USER";

    private final UserMapper userMapper;
    private final RefreshTokenMapper refreshTokenMapper;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public AuthService(
            UserMapper userMapper,
            RefreshTokenMapper refreshTokenMapper,
            JwtService jwtService,
            PasswordEncoder passwordEncoder,
            AppProperties properties) {
        this.userMapper = userMapper;
        this.refreshTokenMapper = refreshTokenMapper;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    public AuthTokensResponse register(String username, String password) {
        if (userMapper.countByUsername(username) > 0) {
            throw ApiException.conflict(ApiErrors.USERNAME_EXISTS);
        }
        LocalDateTime now = Times.nowUtc();
        UserRow row = new UserRow();
        row.setId(UUID.randomUUID().toString());
        row.setUsername(username);
        row.setPasswordHash(passwordEncoder.encode(password));
        row.setRole(DEFAULT_ROLE);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        try {
            userMapper.insert(row);
        } catch (DuplicateKeyException ex) {
            // 并发注册时由唯一索引兜底，语义与先查后插一致。
            throw ApiException.conflict(ApiErrors.USERNAME_EXISTS);
        }
        return issueTokens(row.getId(), row.getUsername(), row.getRole());
    }

    public AuthTokensResponse login(String username, String password) {
        UserRow user = userMapper.findByUsername(username);
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized(ApiErrors.INVALID_CREDENTIALS);
        }
        return issueTokens(user.getId(), user.getUsername(), user.getRole());
    }

    public AuthTokensResponse refresh(String refreshToken) {
        RefreshTokenRow stored = refreshTokenMapper.findWithUserByToken(refreshToken);
        if (stored == null || stored.getExpiresAt().isBefore(Times.nowUtc())) {
            throw ApiException.unauthorized(ApiErrors.INVALID_REFRESH_TOKEN);
        }
        refreshTokenMapper.deleteById(stored.getId());
        return issueTokens(stored.getUserId(), stored.getUsername(), stored.getRole());
    }

    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenMapper.deleteByToken(refreshToken);
        }
    }

    private AuthTokensResponse issueTokens(String userId, String username, String role) {
        String accessToken = jwtService.issue(userId, username, role);
        LocalDateTime now = Times.nowUtc();
        RefreshTokenRow row = new RefreshTokenRow();
        row.setId(UUID.randomUUID().toString());
        row.setUserId(userId);
        row.setToken(randomToken());
        row.setCreatedAt(now);
        row.setExpiresAt(now.plus(properties.getJwt().refreshTtl()).truncatedTo(ChronoUnit.MILLIS));
        refreshTokenMapper.insert(row);
        return new AuthTokensResponse(accessToken, row.getToken(), jwtService.accessTtlSeconds());
    }

    /** 与 Node 的 {@code randomBytes(32).toString('hex')} 同形：64 位小写十六进制。 */
    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}