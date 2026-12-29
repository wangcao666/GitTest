package com.vibecoding.demo.service.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.vibecoding.demo.cache.UserAuthSnapshot;
import com.vibecoding.demo.common.BusinessAuthException;
import com.vibecoding.demo.common.ResponseCode;
import com.vibecoding.demo.entity.user.UserAccount;
import com.vibecoding.demo.entity.user.UserInfo;
import com.vibecoding.demo.mapper.role.RoleMapper;
import com.vibecoding.demo.mapper.user.UserAccountMapper;
import com.vibecoding.demo.mapper.user.UserInfoMapper;
import com.vibecoding.demo.security.LoginUser;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @description: 登录用户加载与认证服务:按账号值直接匹配 sys_user_account,不预先判断账号类型;
 * 密码校验通过后才查询用户信息与角色;按用户 ID 鉴权时优先使用 Redis 快照
 */
@Service
public class DbUserDetailsService {

    private final UserAccountMapper userAccountMapper;
    private final UserInfoMapper userInfoMapper;
    private final RoleMapper roleMapper;
    private final UserAuthService userAuthService;
    private final PasswordEncoder passwordEncoder;

    public DbUserDetailsService(UserAccountMapper userAccountMapper,
                                UserInfoMapper userInfoMapper,
                                RoleMapper roleMapper,
                                UserAuthService userAuthService,
                                PasswordEncoder passwordEncoder) {
        this.userAccountMapper = userAccountMapper;
        this.userInfoMapper = userInfoMapper;
        this.roleMapper = roleMapper;
        this.userAuthService = userAuthService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 账号密码认证:账号表只查询一次,密码校验通过后才查询用户信息与角色
     * <p>
     * 账号不存在 / 密码错误统一抛出 {@link BadCredentialsException}(2004);
     * 账号 / 用户被禁用分别抛出 {@link BusinessAuthException}(2005 / 2006)。
     */
    public LoginUser authenticate(String loginAccount, String rawPassword) {
        UserAccount account = matchAccount(loginAccount);
        if (account == null) {
            // 不暴露"用户不存在",统一提示,避免账号枚举
            throw new BadCredentialsException(ResponseCode.USERNAME_OR_PASSWORD_ERROR.getMessage());
        }

        // 账号状态在账号表内,先校验;禁用时无需继续查询用户与角色
        if (!Boolean.TRUE.equals(account.getEnabled())) {
            throw new BusinessAuthException(ResponseCode.LOGIN_ACCOUNT_DISABLED);
        }

        // 密码校验放在查询用户信息 / 角色之前:密码错误时只查账号表
        if (!passwordEncoder.matches(rawPassword, account.getPassword())) {
            throw new BadCredentialsException(ResponseCode.USERNAME_OR_PASSWORD_ERROR.getMessage());
        }

        UserInfo userInfo = userInfoMapper.selectById(account.getUserId());
        if (userInfo == null) {
            throw new BadCredentialsException(ResponseCode.USERNAME_OR_PASSWORD_ERROR.getMessage());
        }

        // 用户禁用时无需再查询角色
        if (!Boolean.TRUE.equals(userInfo.getEnabled())) {
            throw new BusinessAuthException(ResponseCode.USER_DISABLED);
        }

        return new LoginUser(userInfo.getId(),
                userInfo.getUsername(),
                "",
                true,
                account.getAccountType(),
                buildAuthorities(userInfo.getId()));
    }

    /**
     * 按账号值匹配登录账号;
     * 同一账号值理论上可能同时存在 USERNAME / PHONE 两种记录,优先使用启用中的账号
     */
    private UserAccount matchAccount(String loginAccount) {
        List<UserAccount> accounts = userAccountMapper.selectList(Wrappers.<UserAccount>lambdaQuery()
                .eq(UserAccount::getAccount, loginAccount));
        if (accounts.isEmpty()) {
            return null;
        }
        return accounts.stream()
                .filter(item -> Boolean.TRUE.equals(item.getEnabled()))
                .findFirst()
                .orElse(accounts.get(0));
    }

    /**
     * 按用户 ID 与登录账号类型加载用户
     * <p>
     * 优先使用 Redis 中 1 分钟有效期的鉴权快照,未命中时回源数据库。
     * 禁用以用户级为主:sys_user_info.enabled=0 时,该用户所有现有登录态失效;
     * 账号级禁用不影响已签发的 token。角色/用户状态变更最多延迟 1 分钟生效,
     * 调用 {@link UserAuthService#evictUser(Long)} 可立即生效。
     */
    public LoginUser loadUserByUserId(Long userId, String accountType) {
        if (accountType == null || accountType.trim().isEmpty()) {
            throw new IllegalArgumentException("登录账号类型不能为空");
        }
        UserAuthSnapshot snapshot = userAuthService.getUserAuth(userId);
        return new LoginUser(snapshot.getUserId(),
                snapshot.getUsername(),
                "",
                snapshot.isUserEnabled(),
                accountType.trim(),
                buildAuthorities(snapshot.getRoles()));
    }

    /**
     * 强制回源数据库重新加载用户与角色,并刷新缓存
     * <p>
     * 用于刷新 token 等需要读取最新数据的场景。
     */
    public LoginUser reloadUserByUserId(Long userId, String accountType) {
        userAuthService.evictUser(userId);

        return loadUserByUserId(userId, accountType);
    }

    /**
     * 从角色表加载用户角色,转为 ROLE_USER / ROLE_ADMIN 权限
     */
    private List<GrantedAuthority> buildAuthorities(Long userId) {
        return buildAuthorities(roleMapper.selectRoleCodesByUserId(userId));
    }

    /**
     * 将角色编码转为 Spring Security 权限,自动补齐 ROLE_ 前缀
     */
    private List<GrantedAuthority> buildAuthorities(List<String> roleCodes) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roleCodes == null) {
            return authorities;
        }
        for (String roleCode : roleCodes) {
            if (roleCode == null || roleCode.trim().isEmpty()) {
                continue;
            }
            String code = roleCode.trim();
            if (code.startsWith("ROLE_")) {
                code = code.substring("ROLE_".length());
            }
            authorities.add(new SimpleGrantedAuthority("ROLE_" + code));
        }
        return authorities;
    }
}
