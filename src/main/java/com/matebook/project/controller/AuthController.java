package com.matebook.project.controller;

import com.matebook.project.common.ApiResponse;
import com.matebook.project.dto.LoginRequest;
import com.matebook.project.dto.LoginResponse;
import com.matebook.project.security.JwtTokenProvider;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * @description: 登录鉴权接口
 */
@RestController
@RequestMapping("/auth")
@Validated
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;

    public AuthController(AuthenticationManager authenticationManager, JwtTokenProvider tokenProvider) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
    }

    /**
     * 账号密码登录,成功后签发 JWT
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Validated @RequestBody LoginRequest request) {
        // 交给 AuthenticationManager 完成用户名查找 + 密码比对
        // 失败会抛出 AuthenticationException,由 GlobalExceptionHandler 统一转为 401
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

        String token = tokenProvider.createToken(
                authentication.getName(), authentication.getAuthorities());
        long expiresIn = tokenProvider.getRemainingMillis(token) / 1000;

        return ApiResponse.ok(new LoginResponse(token, "Bearer", expiresIn));
    }

    /**
     * 获取当前登录用户信息(需携带 token)
     */
    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me(@AuthenticationPrincipal UserDetails principal) {
        Map<String, Object> data = new HashMap<>();
        data.put("username", principal.getUsername());
        data.put("roles", new ArrayList<>(principal.getAuthorities()));
        return ApiResponse.ok(data);
    }
}
