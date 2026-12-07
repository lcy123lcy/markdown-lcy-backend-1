package com.lcy.md.common;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * 时间约定：数据库列是 {@code TIMESTAMP(3)}（无时区），统一按 UTC 存取；
 * 响应统一输出 ISO-8601 且以 {@code Z} 结尾，与 NestJS 的 {@code Date.toJSON()} 同形。
 */
public final class Times {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

    private Times() {
    }

    /** 当前 UTC 时间，截断到毫秒（避免 PG 四舍五入造成精度漂移）。 */
    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS);
    }

    /** LocalDateTime(UTC) -> ISO-8601 字符串。 */
    public static String toIso(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.truncatedTo(ChronoUnit.MILLIS).format(ISO);
    }
}