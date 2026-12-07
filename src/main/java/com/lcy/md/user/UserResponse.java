package com.lcy.md.user;

/** 对外暴露的用户信息，与 Node 后端的 {@code UserInfo} 一致。 */
public record UserResponse(String id, String username, String role) {
}