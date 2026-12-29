package com.vibecoding.demo.security;

import com.vibecoding.demo.common.ResponseCode;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * @description: 从 SecurityContextHolder 获取当前登录用户信息的静态工具类
 * <p>
 * 仅依赖 SecurityContext,可在 Controller、Service 等任意位置静态调用。
 * 其中 {@link #getLoginUser()}、{@link #isAuthenticated()}、{@link #hasRole(String)}
 * 在未登录时安全返回;其余方法需要登录,未登录会抛出认证异常。
 */
public final class SecurityUtils {

    private static final String ROLE_PREFIX = "ROLE_";

    private SecurityUtils() {
    }

    /**
     * 获取当前登录用户,未登录或匿名访问时返回 null
     */
    public static LoginUser getLoginUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        return principal instanceof LoginUser ? (LoginUser) principal : null;
    }

    /**
     * 获取当前登录用户,未登录时抛出 AuthenticationCredentialsNotFoundException
     */
    public static LoginUser requireLoginUser() {
        LoginUser loginUser = getLoginUser();
        if (loginUser == null) {
            throw new AuthenticationCredentialsNotFoundException(ResponseCode.UNAUTHORIZED.getMessage());
        }
        return loginUser;
    }

    /**
     * 当前请求是否已登录
     */
    public static boolean isAuthenticated() {
        return getLoginUser() != null;
    }

    /**
     * 当前用户 ID(sys_user_info.id)
     */
    public static Long getUserId() {
        return requireLoginUser().getUserId();
    }

    /**
     * 当前用户名
     */
    public static String getUsername() {
        return requireLoginUser().getUsername();
    }

    /**
     * 当前用户是否启用(用户级禁用后所有现有登录态失效)
     */
    public static boolean isEnabled() {
        return requireLoginUser().isEnabled();
    }

    /**
     * 本次登录使用的账号类型(USERNAME / PHONE)
     */
    public static String getAccountType() {
        return requireLoginUser().getAccountType();
    }

    /**
     * 获取当前用户权限集合,保留 ROLE_ 前缀
     */
    public static Collection<? extends GrantedAuthority> getAuthorities() {
        return requireLoginUser().getAuthorities();
    }

    /**
     * 获取当前用户角色编码,不包含 ROLE_ 前缀,如 [USER, ADMIN]
     */
    public static List<String> getRoles() {
        List<String> roles = new ArrayList<>();
        for (GrantedAuthority authority : requireLoginUser().getAuthorities()) {
            String code = authority.getAuthority();
            if (!StringUtils.hasText(code)) {
                continue;
            }
            roles.add(code.startsWith(ROLE_PREFIX) ? code.substring(ROLE_PREFIX.length()) : code);
        }
        return roles;
    }

    /**
     * 判断当前用户是否拥有指定角色,支持传 ADMIN 或 ROLE_ADMIN,未登录返回 false
     */
    public static boolean hasRole(String roleCode) {
        if (!StringUtils.hasText(roleCode)) {
            return false;
        }
        LoginUser loginUser = getLoginUser();
        if (loginUser == null) {
            return false;
        }
        String expected = roleCode.startsWith(ROLE_PREFIX)
                ? roleCode.substring(ROLE_PREFIX.length())
                : roleCode;
        for (GrantedAuthority authority : loginUser.getAuthorities()) {
            String actual = authority.getAuthority();
            if (actual != null && actual.startsWith(ROLE_PREFIX)) {
                actual = actual.substring(ROLE_PREFIX.length());
            }
            if (expected.equalsIgnoreCase(actual)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 当前用户是否管理员
     */
    public static boolean isAdmin() {
        return hasRole("ADMIN");
    }
}
