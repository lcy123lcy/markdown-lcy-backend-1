package com.lcy.md.common;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 在过滤器 / Security 处理器中直接输出统一错误体（此时 @RestControllerAdvice 尚未介入）。
 *
 * <p>刻意手写 JSON 而不用 Jackson：Spring Boot 4 已默认 Jackson 3（包名为 {@code tools.jackson.*}），
 * 这两个类位于安全链最外层，不应绑死在某个 Jackson 大版本上。
 */
public final class JsonResponses {

    private JsonResponses() {
    }

    public static void write(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                "{\"statusCode\":" + status + ",\"message\":\"" + escape(message) + "\"}");
    }

    /** 按 JSON 规范转义字符串（引号、反斜杠、控制字符）。 */
    private static String escape(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length() + 8);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append("\\u%04x".formatted((int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}