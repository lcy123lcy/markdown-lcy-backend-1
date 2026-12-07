package com.lcy.md.auth;

import java.time.LocalDateTime;

/**
 * {@code "RefreshToken"} 表的一行；{@code username} / {@code role} 来自 JOIN 查询。
 *
 * <p>token 以明文存储，与 Node 后端保持一致，互换后仍可刷新。
 */
public class RefreshTokenRow {

    private String id;
    private String userId;
    private String token;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private String username;
    private String role;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}