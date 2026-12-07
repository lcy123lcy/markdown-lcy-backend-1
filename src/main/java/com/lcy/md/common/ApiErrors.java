package com.lcy.md.common;

/**
 * 与 NestJS 后端保持一致的用户可见文案。
 *
 * <p>前端直接展示 {@code message} 字段，文案改动会改变用户可见行为。
 */
public final class ApiErrors {

    public static final String USERNAME_EXISTS = "用户名已存在";
    public static final String INVALID_CREDENTIALS = "用户名或密码错误";
    public static final String INVALID_REFRESH_TOKEN = "刷新令牌无效或已过期";
    public static final String UNAUTHORIZED = "未认证或令牌无效";
    public static final String FORBIDDEN_DOCUMENT = "无权访问该文档";
    public static final String FORBIDDEN = "无权访问该资源";
    public static final String INTERNAL = "Internal server error";
    public static final String MALFORMED_BODY = "请求体格式错误";
    public static final String ENDPOINT_NOT_FOUND = "接口不存在";
    public static final String DEFAULT_DOCUMENT_TITLE = "未命名文档";

    private ApiErrors() {
    }

    public static String documentNotFound(String id) {
        return "文档 " + id + " 不存在";
    }
}