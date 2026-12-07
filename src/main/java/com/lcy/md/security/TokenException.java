package com.lcy.md.security;

/** 令牌不合法（格式、签名、算法、缺失声明）或已过期。对外统一映射为 401。 */
public class TokenException extends RuntimeException {

    public TokenException(String message) {
        super(message);
    }

    public TokenException(String message, Throwable cause) {
        super(message, cause);
    }
}