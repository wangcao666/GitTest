package com.vibecoding.demo.common;

import org.springframework.security.core.AuthenticationException;

/**
 * @description: 登录流程中的业务认证异常,携带具体 {@link ResponseCode}
 * <p>
 * 在登录流程中直接抛出(由 {@link com.vibecoding.demo.security.DbAuthenticationProvider} 原样传递),
 * 避免默认 {@code DaoAuthenticationProvider} 将异常包装后丢失错误码,
 * 由 {@code GlobalExceptionHandler} 转为对应业务码的 401 响应。
 */
public class BusinessAuthException extends AuthenticationException {

    private static final long serialVersionUID = 1L;

    private final ResponseCode responseCode;

    public BusinessAuthException(ResponseCode responseCode) {
        super(responseCode.getMessage());
        this.responseCode = responseCode;
    }

    public ResponseCode getResponseCode() {
        return responseCode;
    }
}
