package com.lcy.md.auth;

import com.lcy.md.common.Times;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 清理已过期的 refresh token（Node 后端由 Prisma 侧遗留数据自然增长，没有清理任务）。
 *
 * <p>只删 {@code "RefreshToken"}，不影响业务数据；默认每天 03:10 执行一次。
 */
@Component
@ConditionalOnProperty(name = "app.refresh-token-cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class RefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

    private final RefreshTokenMapper refreshTokenMapper;

    public RefreshTokenCleanupJob(RefreshTokenMapper refreshTokenMapper) {
        this.refreshTokenMapper = refreshTokenMapper;
    }

    @Scheduled(cron = "${app.refresh-token-cleanup.cron:0 10 3 * * *}")
    public void purgeExpired() {
        int removed = refreshTokenMapper.deleteExpired(Times.nowUtc());
        if (removed > 0) {
            log.info("已清理过期 refresh token {} 条", removed);
        }
    }
}