package com.lcy.md.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 接管 Spring 默认的 /error，保证容器级错误（应用外的 404、坏请求等）也返回 {@code {statusCode, message}}。
 *
 * <p>Boot 4 把 {@code ErrorController} 移到了 {@code org.springframework.boot.webmvc.error}。
 */
@RestController
public class ErrorEndpoint implements ErrorController {

    @RequestMapping("${server.error.path:/error}")
    public void error(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Object statusAttr = request.getAttribute("jakarta.servlet.error.status_code");
        int status = statusAttr instanceof Integer value ? value : HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        String message = switch (status) {
            case HttpServletResponse.SC_NOT_FOUND -> ApiErrors.ENDPOINT_NOT_FOUND;
            case HttpServletResponse.SC_METHOD_NOT_ALLOWED -> "请求方法不支持";
            case HttpServletResponse.SC_BAD_REQUEST -> ApiErrors.MALFORMED_BODY;
            default -> ApiErrors.INTERNAL;
        };
        JsonResponses.write(response, status, message);
    }
}