package com.vibecoding.demo.service.auth;

import com.vibecoding.demo.cache.UserAuthCache;
import com.vibecoding.demo.cache.UserAuthSnapshot;
import com.vibecoding.demo.common.ResponseCode;
import com.vibecoding.demo.entity.user.UserInfo;
import com.vibecoding.demo.mapper.role.RoleMapper;
import com.vibecoding.demo.mapper.user.UserInfoMapper;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @description: 用户鉴权数据查询与缓存
 * <p>
 * 聚合 sys_user_info(含用户启用状态)与 sys_user_role 角色,
 * 以 1 分钟有效期缓存到 Redis,减轻每次请求的数据库压力。
 * 账号级(sys_user_account)启用状态仅在登录时校验,不进入鉴权缓存。
 */
@Service
public class UserAuthService {

    private static final String ROLE_PREFIX = "ROLE_";

    private final UserInfoMapper userInfoMapper;
    private final RoleMapper roleMapper;
    private final UserAuthCache userAuthCache;

    public UserAuthService(UserInfoMapper userInfoMapper,
                           RoleMapper roleMapper,
                           UserAuthCache userAuthCache) {
        this.userInfoMapper = userInfoMapper;
        this.roleMapper = roleMapper;
        this.userAuthCache = userAuthCache;
    }

    /**
     * 查询用户信息、用户启用状态与角色
     * <p>
     * 优先读取 Redis 缓存;未命中时回源数据库,并写入缓存。
     * 用户级禁用为主:sys_user_info.enabled=0 时,该用户所有现有登录态失效。
     */
    public UserAuthSnapshot getUserAuth(Long userId) {
        if (userId == null) {
            throw new UsernameNotFoundException(ResponseCode.USER_NOT_FOUND.getMessage());
        }

        UserAuthSnapshot cached = userAuthCache.get(userId);
        if (cached != null) {
            return cached;
        }

        UserInfo userInfo = userInfoMapper.selectById(userId);
        if (userInfo == null) {
            throw new UsernameNotFoundException(ResponseCode.USER_NOT_FOUND.getMessage());
        }

        UserAuthSnapshot snapshot = new UserAuthSnapshot();
        snapshot.setUserId(userInfo.getId());
        snapshot.setUsername(userInfo.getUsername());
        snapshot.setRealName(userInfo.getRealName());
        snapshot.setPhone(userInfo.getPhone());
        snapshot.setEmail(userInfo.getEmail());
        snapshot.setUserEnabled(Boolean.TRUE.equals(userInfo.getEnabled()));
        snapshot.setRoles(normalizeRoles(roleMapper.selectRoleCodesByUserId(userId)));

        userAuthCache.put(snapshot);
        return snapshot;
    }

    /**
     * 清除用户缓存
     * <p>
     * 角色、用户状态或用户资料变更后调用,可让变更立即生效;
     * 不调用则最多等待 1 分钟 TTL 到期。
     */
    public void evictUser(Long userId) {
        userAuthCache.evict(userId);
    }

    private List<String> normalizeRoles(List<String> roleCodes) {
        List<String> roles = new ArrayList<>();
        if (roleCodes == null) {
            return roles;
        }
        for (String roleCode : roleCodes) {
            if (roleCode == null || roleCode.trim().isEmpty()) {
                continue;
            }
            String code = roleCode.trim();
            if (code.startsWith(ROLE_PREFIX)) {
                code = code.substring(ROLE_PREFIX.length());
            }
            roles.add(code);
        }
        return roles;
    }
}
