package com.lcy.md.health;

import com.lcy.md.common.Times;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 与 Node 后端同形同路径的健康检查（不带 {@code /api} 前缀）。
 *
 * <p>数据库探测失败时仍返回 200 且 {@code db=error}，避免探活把整个实例摘掉。
 */
@RestController
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private static final String SERVICE_NAME = "markdown-lcy-backend-java";

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        String db = "ok";
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        } catch (RuntimeException ex) {
            db = "error";
            log.warn("健康检查数据库探测失败", ex);
        }
        // 时间源统一走 Times.nowUtc()：截断到毫秒并按 UTC 墙钟格式化，与写库、文档响应保持同一套约定
        String timestamp = Times.toIso(Times.nowUtc());
        return new HealthResponse("ok", timestamp, SERVICE_NAME, db);
    }

    /** 字段顺序与 Node 一致：status、timestamp、service、db。 */
    public record HealthResponse(String status, String timestamp, String service, String db) {
    }
}