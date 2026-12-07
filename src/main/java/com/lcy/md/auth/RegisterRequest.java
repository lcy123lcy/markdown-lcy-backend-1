package com.lcy.md.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 注册请求；长度上限只做防滥用，不改变 Node 侧的既有行为。 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空")
        @Size(max = 100, message = "用户名长度不能超过 100")
        String username,

        @NotBlank(message = "密码不能为空")
        @Size(max = 200, message = "密码长度不能超过 200")
        String password) {
}