package com.vibecoding.demo.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * @description: 用户鉴权快照的 Redis 缓存
 * <p>
 * 采用 Cache-Aside 模式,固定有效期 1 分钟。Redis 不可用时读取/写入均降级,
 * 不影响正常的数据库查询与登录鉴权。
 */
@Component
public class UserAuthCache {

    /** 缓存 key 前缀,完整 key 形如 vibeCodingDemo:auth:user:1 */
    public static final String KEY_PREFIX = "vibeCodingDemo:auth:user:";

    /** 缓存有效期:1 分钟 */
    public static final Duration TTL = Duration.ofMinutes(1);

    private static final Logger log = LoggerFactory.getLogger(UserAuthCache.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public UserAuthCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 读取缓存,未命中或 Redis 异常时返回 null
     */
    public UserAuthSnapshot get(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            String json = redisTemplate.opsForValue().get(key(userId));
            if (!StringUtils.hasText(json)) {
                return null;
            }
            return objectMapper.readValue(json, UserAuthSnapshot.class);
        } catch (Exception e) {
            log.warn("读取用户缓存失败,降级查询数据库, userId={}, error={}", userId, e.getMessage());
            return null;
        }
    }

    /**
     * 写入缓存并设置 1 分钟有效期
     */
    public void put(UserAuthSnapshot snapshot) {
        if (snapshot == null || snapshot.getUserId() == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(snapshot);
            redisTemplate.opsForValue().set(key(snapshot.getUserId()), json, TTL);
        } catch (Exception e) {
            log.warn("写入用户缓存失败,本次请求继续使用数据库结果, userId={}, error={}",
                    snapshot.getUserId(), e.getMessage());
        }
    }

    /**
     * 删除缓存。用户信息、账号状态或角色变更后可调用,使变更立即生效
     */
    public void evict(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            redisTemplate.delete(key(userId));
        } catch (Exception e) {
            log.warn("删除用户缓存失败, userId={}, error={}", userId, e.getMessage());
        }
    }

    /**
     * 拼装缓存 key
     */
    public static String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
