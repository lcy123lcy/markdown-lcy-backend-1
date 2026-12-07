package com.lcy.md.health;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * 覆盖 spec「健康检查」的两条场景：
 *
 * <ul>
 *   <li>数据库可用 → 200 且 {@code db=ok}；</li>
 *   <li>数据库探测失败 → <b>仍然 200</b> 且 {@code db=error}，服务不能因为探活失败而崩。</li>
 * </ul>
 *
 * <p>用 mock 的 {@link JdbcTemplate} 制造失败，避免真的把数据库停掉；
 * standalone MockMvc 只测控制器这一段，不连库、不启动 Spring 上下文，
 * 所以这两个用例在没有 PostgreSQL 的 CI 上也能跑。
 */
class HealthControllerTest {

    /** 探测成功：db=ok，时间戳是 UTC 的 ISO-8601（与 Node 的 Date.toJSON 同形）。 */
    @Test
    void reportsDbOkWhenProbeSucceeds() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        // 控制器内部的探活语句固定是 SELECT 1
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);

        mockMvcWith(jdbc).perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.db").value("ok"))
                .andExpect(jsonPath("$.service").value("markdown-lcy-backend-java"))
                // 形如 2026-12-06T08:23:36.385Z：毫秒精度 + Z 结尾
                .andExpect(jsonPath("$.timestamp").value(Matchers.matchesPattern(
                        "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z")));
    }

    /** 探测失败：请求仍返回 200，只把 db 降级为 error —— 探活结果不该把实例摘掉。 */
    @Test
    void reportsDbErrorWithoutFailingRequest() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT 1", Integer.class))
                .thenThrow(new DataAccessResourceFailureException("database is down"));

        mockMvcWith(jdbc).perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.db").value("error"));
    }

    /** 统一构建 standalone MockMvc，避免两条用例重复样板代码。 */
    private MockMvc mockMvcWith(JdbcTemplate jdbc) {
        return MockMvcBuilders.standaloneSetup(new HealthController(jdbc)).build();
    }
}
