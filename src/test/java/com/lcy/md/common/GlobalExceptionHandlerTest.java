package com.lcy.md.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 覆盖 spec「统一错误契约 - 未捕获异常」这条场景：
 * 业务代码抛出的未处理异常必须变成 500 + {@code {statusCode, message}}，
 * 而不是 Spring 默认的 ProblemDetail（{@code type/title/status/detail}）或 HTML 错误页。
 *
 * <p>做法：在 standalone MockMvc 里挂一个"故意抛异常"的测试控制器，再注册真实的
 * {@link GlobalExceptionHandler}。这样既不启动 Spring 上下文、不连数据库，
 * 又能验证 advice 的真实行为与 JSON 序列化结果。
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // 只注册被测 advice；控制器用测试内部替身，确保异常确实来自"业务代码"
        mockMvc = MockMvcBuilders.standaloneSetup(new ExplodingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /** 未捕获异常 → 500，且响应体结构与 Node 后端一致（仅 statusCode + message）。 */
    @Test
    void unexpectedExceptionReturns500WithNodeCompatibleBody() throws Exception {
        mockMvc.perform(get("/boom"))
                // 状态码必须是 500，不能因为兜底缺失而变成 Servlet 异常或 400
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                // 与 Node 相同的字段与文案
                .andExpect(jsonPath("$.statusCode").value(500))
                .andExpect(jsonPath("$.message").value(ApiErrors.INTERNAL))
                // 明确断言没有 ProblemDetail 的字段，防止有人重新打开 problemdetails
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.detail").doesNotExist());
    }

    /** 仅用于制造异常的最小控制器：模拟空指针、下游超时这类未预期错误。 */
    @RestController
    static class ExplodingController {

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("boom");
        }
    }
}
