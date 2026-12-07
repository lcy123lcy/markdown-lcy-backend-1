package com.lcy.md.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 应用配置（application.yml 的 {@code app.*}）。
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Cors cors = new Cors();

    public Jwt getJwt() {
        return jwt;
    }

    public void setJwt(Jwt jwt) {
        this.jwt = jwt;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public static class Jwt {
        /** 必须与 Node 后端一致，令牌才能互认。 */
        private String secret = "dev-secret-change-in-production";
        /** 形如 15m、1h、7d；纯数字按秒处理。 */
        private String accessTokenTtl = "15m";
        private String refreshTokenTtl = "7d";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getAccessTokenTtl() {
            return accessTokenTtl;
        }

        public void setAccessTokenTtl(String accessTokenTtl) {
            this.accessTokenTtl = accessTokenTtl;
        }

        public String getRefreshTokenTtl() {
            return refreshTokenTtl;
        }

        public void setRefreshTokenTtl(String refreshTokenTtl) {
            this.refreshTokenTtl = refreshTokenTtl;
        }

        public Duration accessTtl() {
            return Durations.parse(accessTokenTtl, Duration.ofMinutes(15));
        }

        public Duration refreshTtl() {
            return Durations.parse(refreshTokenTtl, Duration.ofDays(7));
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:3000", "http://127.0.0.1:3000");

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }
}