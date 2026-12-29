package com.vibecoding.demo.security;

import com.vibecoding.demo.service.auth.DbUserDetailsService;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

/**
 * @description: 自定义登录认证 Provider
 * <p>
 * 登录认证委托给 {@link DbUserDetailsService#authenticate(String, String)}:
 * 先查账号表并校验账号状态、密码,通过后才查询用户信息与角色,
 * 避免密码错误时产生多余查询。
 * <p>
 * 账号 / 用户禁用时抛出的 {@link com.vibecoding.demo.common.BusinessAuthException}
 * 会被原样传递,避免默认 {@code DaoAuthenticationProvider} 包装异常导致
 * 2005 / 2006 错误码丢失。
 */
@Component
public class DbAuthenticationProvider implements AuthenticationProvider {

    private final DbUserDetailsService userDetailsService;

    public DbAuthenticationProvider(DbUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String loginAccount = authentication.getName();
        String rawPassword = authentication.getCredentials() == null
                ? null
                : authentication.getCredentials().toString();

        LoginUser loginUser = userDetailsService.authenticate(loginAccount, rawPassword);
        return new UsernamePasswordAuthenticationToken(
                loginUser, null, loginUser.getAuthorities());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
