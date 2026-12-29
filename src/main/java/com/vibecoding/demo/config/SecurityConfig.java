package com.vibecoding.demo.config;

import com.vibecoding.demo.security.DbAuthenticationProvider;
import com.vibecoding.demo.security.JwtAuthenticationFilter;
import com.vibecoding.demo.security.Md5PasswordEncoder;
import com.vibecoding.demo.security.RestAccessDeniedHandler;
import com.vibecoding.demo.security.RestAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * @description: Spring Security 核心配置
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          RestAuthenticationEntryPoint authenticationEntryPoint,
                          RestAccessDeniedHandler accessDeniedHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    /**
     * 登录用户由 {@link com.vibecoding.demo.service.auth.DbUserDetailsService} 加载,
     * 账号密码校验由 {@link DbAuthenticationProvider} 完成。
     * 使用自定义 Provider 可让账号 / 用户禁用异常携带具体 ResponseCode,
     * 避免默认 DaoAuthenticationProvider 包装异常导致错误码丢失。
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 前后端分离 + JWT,不使用 Cookie,无需 CSRF 防护
                .csrf().disable()
                // 无状态:完全不创建/使用 HttpSession
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .authorizeRequests()
                    // 登录接口放行
                    .antMatchers("/auth/login").permitAll()
                    // 管理端接口仅 ADMIN 角色可访问
                    .antMatchers("/admin/**").hasRole("ADMIN")
                    // 其余接口均需登录
                    .anyRequest().authenticated()
                .and()
                .exceptionHandling()
                    // 未认证 → 401 JSON
                    .authenticationEntryPoint(authenticationEntryPoint)
                    // 权限不足 → 403 JSON
                    .accessDeniedHandler(accessDeniedHandler)
                .and()
                // 在默认用户名密码过滤器之前插入 JWT 过滤器
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 登录时执行账号密码校验的核心组件
     */
    @Bean
    public AuthenticationManager authenticationManager(DbAuthenticationProvider authenticationProvider) {
        // 显式使用自定义 Provider,确保账号 / 用户禁用异常不被默认 Provider 包装
        return new ProviderManager(authenticationProvider);
    }

    /**
     * 密码编码器:与 sys_user_account.password 中的 MD5 密文匹配
     * <p>
     * 声明为 static,创建该 Bean 时无需先实例化 SecurityConfig,
     * 避免 SecurityConfig → JwtAuthenticationFilter → DbUserDetailsService
     * → PasswordEncoder → SecurityConfig 的循环依赖。
     */
    @Bean
    public static PasswordEncoder passwordEncoder() {
        return new Md5PasswordEncoder();
    }
}
