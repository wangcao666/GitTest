package com.vibecoding.demo.controller.auth;

import com.vibecoding.demo.common.ApiResponse;
import com.vibecoding.demo.dto.auth.LoginRequest;
import com.vibecoding.demo.dto.auth.LoginResponse;
import com.vibecoding.demo.dto.user.UserProfileResponse;
import com.vibecoding.demo.security.JwtTokenProvider;
import com.vibecoding.demo.security.LoginUser;
import com.vibecoding.demo.service.auth.DbUserDetailsService;
import com.vibecoding.demo.service.user.UserProfileService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @description: 登录鉴权接口
 */
@RestController
@RequestMapping("/auth")
@Validated
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final UserProfileService userProfileService;
    private final DbUserDetailsService userDetailsService;

    public AuthController(AuthenticationManager authenticationManager,
                          JwtTokenProvider tokenProvider,
                          UserProfileService userProfileService,
                          DbUserDetailsService userDetailsService) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
        this.userProfileService = userProfileService;
        this.userDetailsService = userDetailsService;
    }

    /**
     * 账号密码登录:用户名或手机号均可,成功后签发 JWT
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Validated @RequestBody LoginRequest request) {
        // 交给 AuthenticationManager 完成账号加载、状态校验与密码比对
        // 失败会抛出 AuthenticationException,由 GlobalExceptionHandler 统一转为 401
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = tokenProvider.createToken(loginUser);
        long expiresIn = tokenProvider.getRemainingMillis(token) / 1000;

        return ApiResponse.ok(new LoginResponse(token, "Bearer", expiresIn));
    }

    /**
     * 使用当前登录态刷新 JWT:强制回源数据库重新加载角色并刷新缓存,再重新签发 token
     */
    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(@AuthenticationPrincipal LoginUser loginUser) {
        LoginUser freshLoginUser = userDetailsService.reloadUserByUserId(
                loginUser.getUserId(), loginUser.getAccountType());
        String token = tokenProvider.createToken(freshLoginUser);
        long expiresIn = tokenProvider.getRemainingMillis(token) / 1000;
        return ApiResponse.ok(new LoginResponse(token, "Bearer", expiresIn));
    }

    /**
     * 获取当前登录用户信息(需携带 token),包含用户基本信息与角色
     */
    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> me(@AuthenticationPrincipal LoginUser loginUser) {
        return ApiResponse.ok(userProfileService.getProfile(loginUser));
    }
}
