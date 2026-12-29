package com.vibecoding.demo.dto.auth;

import javax.validation.constraints.NotBlank;

/**
 * @description: 登录请求参数,username 字段兼容用户名与手机号两种登录账号
 */
public class LoginRequest {

    @NotBlank(message = "用户名或手机号不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    public LoginRequest() {
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
