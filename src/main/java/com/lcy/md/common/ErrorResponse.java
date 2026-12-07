package com.lcy.md.common;

/**
 * 统一错误响应体：{@code {"statusCode": 400, "message": "..."}}。
 *
 * <p>字段名与 NestJS 后端完全一致——前端在 {@code data.message} 上做错误提示。
 */
public record ErrorResponse(int statusCode, String message) {
}