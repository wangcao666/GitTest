package com.vibecoding.demo.service.user;

import com.vibecoding.demo.cache.UserAuthSnapshot;
import com.vibecoding.demo.dto.user.UserProfileResponse;
import com.vibecoding.demo.security.LoginUser;
import com.vibecoding.demo.service.auth.UserAuthService;
import org.springframework.stereotype.Service;

/**
 * @description: 查询当前登录用户的完整信息
 */
@Service
public class UserProfileService {

    private final UserAuthService userAuthService;

    public UserProfileService(UserAuthService userAuthService) {
        this.userAuthService = userAuthService;
    }

    public UserProfileResponse getProfile(LoginUser loginUser) {
        // 与鉴权共用同一份缓存快照,避免 /auth/me 重复查询数据库
        UserAuthSnapshot snapshot = userAuthService.getUserAuth(loginUser.getUserId());

        UserProfileResponse profile = new UserProfileResponse();
        profile.setUserId(snapshot.getUserId());
        profile.setUsername(snapshot.getUsername());
        profile.setRealName(snapshot.getRealName());
        profile.setPhone(snapshot.getPhone());
        profile.setEmail(snapshot.getEmail());
        // enabled 为主开关(用户级);账号级禁用只在登录时拦截,不影响已有 token
        profile.setAccountType(loginUser.getAccountType());
        profile.setEnabled(snapshot.isUserEnabled());
        profile.setRoles(snapshot.getRoles());
        return profile;
    }
}
