package com.lcy.md.security;

/**
 * 从 access token 解析出的当前用户，与 NestJS 的 {@code JwtPayload} 对应。
 */
public record AuthPrincipal(String id, String username, String role) {

    public static final String ROLE_ADMIN = "ADMIN";

    public boolean isAdmin() {
        return ROLE_ADMIN.equals(role);
    }
}