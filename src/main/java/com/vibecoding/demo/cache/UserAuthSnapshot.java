package com.vibecoding.demo.cache;

import java.util.ArrayList;
import java.util.List;

/**
 * @description: 用户鉴权快照,缓存用户信息、用户启用状态与角色
 * <p>
 * 仅保存鉴权所需数据,不包含密码。Redis 中以 JSON 形式存储。
 * <p>
 * 禁用策略:用户级禁用(sys_user_info.enabled=0)为主,现有登录态全部失效;
 * 账号级禁用(sys_user_account.enabled=0)为辅,仅在登录时校验,不影响已签发的 token。
 */
public class UserAuthSnapshot {

    /** 用户 ID(sys_user_info.id) */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 姓名 */
    private String realName;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 用户是否启用(sys_user_info.enabled):0 表示所有登录方式及现有登录态失效 */
    private boolean userEnabled;

    /** 角色编码,如 USER、ADMIN,不带 ROLE_ 前缀 */
    private List<String> roles = new ArrayList<>();

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRealName() {
        return realName;
    }

    public void setRealName(String realName) {
        this.realName = realName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isUserEnabled() {
        return userEnabled;
    }

    public void setUserEnabled(boolean userEnabled) {
        this.userEnabled = userEnabled;
    }

    public List<String> getRoles() {
        return roles;
    }

    public void setRoles(List<String> roles) {
        this.roles = roles == null ? new ArrayList<>() : new ArrayList<>(roles);
    }
}
