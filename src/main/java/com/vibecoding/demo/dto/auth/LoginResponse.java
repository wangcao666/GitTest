package com.vibecoding.demo.dto.auth;

/**
 * @description: 登录成功响应,携带 JWT 令牌
 */
public class LoginResponse {

    private String token;
    /** 请求头中使用的 token 类型 */
    private String tokenType;
    /** 有效期(秒) */
    private long expiresIn;

    public LoginResponse() {
    }

    public LoginResponse(String token, String tokenType, long expiresIn) {
        this.token = token;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
    }

    public String getToken() {
        return token;
    }

    public String getTokenType() {
        return tokenType;
    }

    public long getExpiresIn() {
        return expiresIn;
    }
}
