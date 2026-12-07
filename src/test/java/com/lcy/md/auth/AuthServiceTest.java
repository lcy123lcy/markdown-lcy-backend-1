package com.lcy.md.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lcy.md.common.ApiErrors;
import com.lcy.md.common.ApiException;
import com.lcy.md.common.Times;
import com.lcy.md.config.AppProperties;
import com.lcy.md.security.JwtService;
import com.lcy.md.user.UserMapper;
import com.lcy.md.user.UserRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private RefreshTokenMapper refreshTokenMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);
    private AppProperties properties;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        properties = new AppProperties();
        jwtService = new JwtService(properties);
        authService = new AuthService(userMapper, refreshTokenMapper, jwtService, passwordEncoder, properties);
    }

    @Test
    void registerRejectsExistingUsername() {
        when(userMapper.countByUsername("alice")).thenReturn(1);

        assertThatThrownBy(() -> authService.register("alice", "secret"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getMessage()).isEqualTo(ApiErrors.USERNAME_EXISTS);
                });
        verify(userMapper, never()).insert(any());
    }

    @Test
    void registerCreatesUserAndIssuesTokens() {
        when(userMapper.countByUsername("bob")).thenReturn(0);
        when(userMapper.insert(any())).thenReturn(1);
        when(refreshTokenMapper.insert(any())).thenReturn(1);

        AuthTokensResponse tokens = authService.register("bob", "secret");

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(tokens.refreshToken()).hasSize(64);
        assertThat(tokens.expiresIn()).isEqualTo(900);
        assertThat(jwtService.parse(tokens.accessToken()).username()).isEqualTo("bob");
        verify(userMapper).insert(argThat(row -> "USER".equals(row.getRole())
                && row.getUsername().equals("bob")
                && passwordEncoder.matches("secret", row.getPasswordHash())
                && row.getId() != null));
    }

    @Test
    void loginRejectsUnknownUser() {
        when(userMapper.findByUsername("ghost")).thenReturn(null);

        assertThatThrownBy(() -> authService.login("ghost", "secret"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getMessage()).isEqualTo(ApiErrors.INVALID_CREDENTIALS);
                });
    }

    @Test
    void loginRejectsWrongPassword() {
        when(userMapper.findByUsername("bob")).thenReturn(user("u1", "bob", "secret"));

        assertThatThrownBy(() -> authService.login("bob", "wrong"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void loginAcceptsNodeStyleBcryptHash() {
        UserRow row = user("u1", "bob", "secret");
        when(userMapper.findByUsername("bob")).thenReturn(row);
        when(refreshTokenMapper.insert(any())).thenReturn(1);

        AuthTokensResponse tokens = authService.login("bob", "secret");

        assertThat(tokens.accessToken()).isNotBlank();
        assertThat(jwtService.parse(tokens.accessToken()).role()).isEqualTo("USER");
    }

    @Test
    void refreshRotatesTokenAndDeletesOldOne() {
        RefreshTokenRow stored = new RefreshTokenRow();
        stored.setId("rt1");
        stored.setUserId("u1");
        stored.setToken("old-token");
        stored.setUsername("bob");
        stored.setRole("USER");
        stored.setExpiresAt(Times.nowUtc().plusDays(1));
        when(refreshTokenMapper.findWithUserByToken("old-token")).thenReturn(stored);
        when(refreshTokenMapper.insert(any())).thenReturn(1);

        AuthTokensResponse tokens = authService.refresh("old-token");

        assertThat(tokens.refreshToken()).isNotEqualTo("old-token");
        verify(refreshTokenMapper).deleteById("rt1");
    }

    @Test
    void refreshRejectsExpiredToken() {
        RefreshTokenRow stored = new RefreshTokenRow();
        stored.setId("rt1");
        stored.setToken("old-token");
        stored.setExpiresAt(Times.nowUtc().minusMinutes(1));
        when(refreshTokenMapper.findWithUserByToken("old-token")).thenReturn(stored);

        assertThatThrownBy(() -> authService.refresh("old-token"))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getMessage()).isEqualTo(ApiErrors.INVALID_REFRESH_TOKEN);
                });
        verify(refreshTokenMapper, never()).deleteById(any());
    }

    @Test
    void refreshRejectsUnknownToken() {
        when(refreshTokenMapper.findWithUserByToken("nope")).thenReturn(null);

        assertThatThrownBy(() -> authService.refresh("nope")).isInstanceOf(ApiException.class);
    }

    @Test
    void logoutIgnoresBlankToken() {
        authService.logout("  ");
        authService.logout(null);

        verify(refreshTokenMapper, never()).deleteByToken(any());
    }

    @Test
    void logoutDeletesToken() {
        authService.logout("old-token");

        verify(refreshTokenMapper).deleteByToken("old-token");
    }

    private UserRow user(String id, String username, String rawPassword) {
        UserRow row = new UserRow();
        row.setId(id);
        row.setUsername(username);
        row.setPasswordHash(passwordEncoder.encode(rawPassword));
        row.setRole("USER");
        return row;
    }
}