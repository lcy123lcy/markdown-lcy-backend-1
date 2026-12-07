package com.lcy.md.auth;

/** 登出允许不带 body（Node 侧为 {@code body?.refreshToken}），因此字段不加校验注解。 */
public record LogoutRequest(String refreshToken) {
}