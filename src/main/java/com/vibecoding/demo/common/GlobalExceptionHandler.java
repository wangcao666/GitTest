package com.vibecoding.demo.common;

import com.vibecoding.demo.common.ResponseCode;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountExpiredException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * @description: 全局异常处理,把认证/校验异常转成统一 JSON 响应
 * <p>
 * 错误码与默认提示统一由 {@link ResponseCode} 管理。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 账号或密码错误 */
    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleBadCredentials(BadCredentialsException e) {
        return ApiResponse.error(ResponseCode.USERNAME_OR_PASSWORD_ERROR);
    }

    /** 登录流程中的业务认证异常:携带具体 ResponseCode(账号 / 用户禁用等) */
    @ExceptionHandler(BusinessAuthException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleBusinessAuth(BusinessAuthException e) {
        return ApiResponse.error(e.getResponseCode());
    }

    /** 账号状态异常:禁用 / 锁定 / 过期(禁用提示由抛出方携带具体文案) */
    @ExceptionHandler({DisabledException.class, LockedException.class,
            AccountExpiredException.class, CredentialsExpiredException.class})
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleAccountState(AuthenticationException e) {
        String message = StringUtils.hasText(e.getMessage())
                ? e.getMessage()
                : ResponseCode.ACCOUNT_STATE_ABNORMAL.getMessage();
        return ApiResponse.error(ResponseCode.UNAUTHORIZED, message);
    }

    /** 其他认证异常兜底 */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<Void> handleAuthentication(AuthenticationException e) {
        return ApiResponse.error(ResponseCode.AUTH_FAILED);
    }

    /** 参数校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return ApiResponse.error(ResponseCode.BAD_REQUEST, message);
    }

    /** @PreAuthorize 抛出的权限不足 */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiResponse<Void> handleAccessDenied(AccessDeniedException e) {
        return ApiResponse.error(ResponseCode.FORBIDDEN);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleOther(Exception e) {
        return ApiResponse.error(ResponseCode.INTERNAL_ERROR);
    }
}
