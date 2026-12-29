package com.vibecoding.demo.entity.user;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * @description: 用户账号实体,对应表 sys_user_account,存储登录账号与密码
 */
@TableName("sys_user_account")
public class UserAccount {

    /** 账号类型:用户名登录 */
    public static final String ACCOUNT_TYPE_USERNAME = "USERNAME";

    /** 账号类型:手机号登录 */
    public static final String ACCOUNT_TYPE_PHONE = "PHONE";

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户 ID,关联 sys_user_info.id */
    private Long userId;

    /** 账号类型:USERNAME / PHONE */
    private String accountType;

    /** 登录账号(用户名或手机号) */
    private String account;

    /** MD5 加密后的密码 */
    private String password;

    /** 是否启用 */
    private Boolean enabled;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public String getAccount() {
        return account;
    }

    public void setAccount(String account) {
        this.account = account;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
