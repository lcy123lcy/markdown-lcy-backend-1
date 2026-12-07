package com.lcy.md.auth;

/** 与 Node 后端的 {@code AuthTokens} 结构一致。 */
public record AuthTokensResponse(String accessToken, String refreshToken, long expiresIn) {
}