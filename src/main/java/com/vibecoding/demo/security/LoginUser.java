package com.vibecoding.demo.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * @description: 登录用户主体,携带用户 ID、登录账号类型与账号状态
 * <p>
 * {@code accountType} 记录本次登录使用的账号类型(USERNAME / PHONE),
 * 账号启用状态按该类型对应的 sys_user_account 行判断。
 */
public class LoginUser implements UserDetails {

    private static final long serialVersionUID = 1L;

    /** 用户 ID,对应 sys_user_info.id */
    private final Long userId;

    /** 用户名(展示名) */
    private final String username;

    /** MD5 密码,仅登录校验阶段使用 */
    private final String password;

    /** 当前登录账号是否启用(按 accountType 对应的账号判断) */
    private final boolean enabled;

    /** 登录账号类型:USERNAME / PHONE,来自 sys_user_account.account_type */
    private final String accountType;

    /** 角色权限 */
    private final List<GrantedAuthority> authorities;

    public LoginUser(Long userId, String username, String password, boolean enabled, String accountType,
                     Collection<? extends GrantedAuthority> authorities) {
        this.userId = userId;
        this.username = username;
        this.password = password;
        this.enabled = enabled;
        this.accountType = accountType;
        this.authorities = authorities == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(authorities));
    }

    public Long getUserId() {
        return userId;
    }

    /**
     * 本次登录使用的账号类型(USERNAME / PHONE)
     */
    public String getAccountType() {
        return accountType;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /**
     * 当前登录账号是否启用,按 {@link #getAccountType()} 对应的账号判断
     */
    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
