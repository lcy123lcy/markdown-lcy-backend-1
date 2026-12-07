package com.lcy.md;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Markdown-LCY Java 后端启动类。
 *
 * <p>与 NestJS 后端（3001）并存，监听 3002；共享同一个 PostgreSQL 库与 JWT 密钥。
 *
 * <p>排除 {@link UserDetailsServiceAutoConfiguration}：认证完全由 JWT 过滤器负责，
 * 否则 Boot 会额外造一个内存用户并打印随机密码，徒增困惑。
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
@ConfigurationPropertiesScan
@MapperScan(value = "com.lcy.md", annotationClass = Mapper.class)
public class MdApplication {

    public static void main(String[] args) {
        SpringApplication.run(MdApplication.class, args);
    }
}