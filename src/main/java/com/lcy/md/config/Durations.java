package com.lcy.md.config;

import java.time.Duration;

/**
 * 解析 NestJS 后端使用的过期时间写法（{@code 15m} / {@code 7d} / {@code 3600}），
 * 保证两套后端的 access/refresh 有效期语义一致。
 */
public final class Durations {

    private Durations() {
    }

    public static Duration parse(String raw, Duration fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String value = raw.trim();
        char unit = value.charAt(value.length() - 1);
        if (Character.isDigit(unit)) {
            try {
                return Duration.ofSeconds(Long.parseLong(value));
            } catch (NumberFormatException ex) {
                return fallback;
            }
        }
        long amount;
        try {
            amount = Long.parseLong(value.substring(0, value.length() - 1));
        } catch (NumberFormatException ex) {
            return fallback;
        }
        return switch (unit) {
            case 's' -> Duration.ofSeconds(amount);
            case 'm' -> Duration.ofMinutes(amount);
            case 'h' -> Duration.ofHours(amount);
            case 'd' -> Duration.ofDays(amount);
            default -> fallback;
        };
    }
}