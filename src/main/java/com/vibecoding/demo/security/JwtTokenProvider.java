package com.vibecoding.demo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @description: JWT 令牌的生成、解析与校验
 * <p>
 * JWT 载荷约定:subject 存用户 ID,username/accountType/roles 私有声明存用户名、登录账号类型与角色。
 */
@Component
public class JwtTokenProvider {

    /** 用户名私有声明 */
    private static final String CLAIM_USERNAME = "username";

    /** 登录账号类型私有声明(USERNAME / PHONE) */
    private static final String CLAIM_ACCOUNT_TYPE = "accountType";

    /** 角色私有声明 */
    private static final String CLAIM_ROLES = "roles";

    private final Key secretKey;
    private final long tokenValidityInMilliseconds;

    public JwtTokenProvider(@Value("${jwt.secret}") String secret,
                            @Value("${jwt.expiration-ms}") long expirationMs) {
        // HS256 要求密钥至少 32 字节
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.tokenValidityInMilliseconds = expirationMs;
    }

    /**
     * 根据登录用户生成 JWT:subject = 用户 ID,用户名、登录账号类型、角色放入私有声明
     */
    public String createToken(LoginUser loginUser) {
        if (loginUser.getUserId() == null) {
            throw new IllegalArgumentException("用户 ID 不能为空,无法签发 JWT");
        }
        if (!StringUtils.hasText(loginUser.getAccountType())) {
            throw new IllegalArgumentException("登录账号类型不能为空,无法签发 JWT");
        }

        Date now = new Date();
        Date expiry = new Date(now.getTime() + tokenValidityInMilliseconds);

        List<String> roles = new ArrayList<>();
        for (GrantedAuthority authority : loginUser.getAuthorities()) {
            roles.add(authority.getAuthority());
        }

        return Jwts.builder()
                .setSubject(String.valueOf(loginUser.getUserId()))
                .claim(CLAIM_USERNAME, loginUser.getUsername())
                .claim(CLAIM_ACCOUNT_TYPE, loginUser.getAccountType())
                .claim(CLAIM_ROLES, roles)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 从 JWT 中还原认证信息,供后续过滤器按账号类型重新加载用户
     */
    public Authentication getAuthentication(String token) {
        Claims claims = parseClaims(token);

        Long userId = parseUserId(claims.getSubject());
        String username = claims.get(CLAIM_USERNAME, String.class);
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("JWT 缺少 username 声明");
        }
        String accountType = claims.get(CLAIM_ACCOUNT_TYPE, String.class);
        if (!StringUtils.hasText(accountType)) {
            throw new IllegalArgumentException("JWT 缺少 accountType 声明");
        }

        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        List<?> roles = claims.get(CLAIM_ROLES, List.class);
        if (roles != null) {
            for (Object role : roles) {
                if (role != null) {
                    authorities.add(new SimpleGrantedAuthority(role.toString()));
                }
            }
        }

        // JWT 无状态场景下密码置空,账号启用状态由过滤器按 accountType 重新加载
        LoginUser principal = new LoginUser(userId, username, "", true, accountType, authorities);
        return new UsernamePasswordAuthenticationToken(principal, token, authorities);
    }

    /**
     * 校验令牌是否有效(签名正确、未过期,且包含用户 ID、username 与 accountType 声明)
     */
    public boolean validateToken(String token) {
        try {
            Claims claims = parseClaims(token);
            parseUserId(claims.getSubject());
            String username = claims.get(CLAIM_USERNAME, String.class);
            String accountType = claims.get(CLAIM_ACCOUNT_TYPE, String.class);
            return username != null && !username.trim().isEmpty()
                    && StringUtils.hasText(accountType);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 获取令牌剩余有效时长(毫秒)
     */
    public long getRemainingMillis(String token) {
        Claims claims = parseClaims(token);
        return Math.max(0, claims.getExpiration().getTime() - System.currentTimeMillis());
    }

    /**
     * subject 必须是用户 ID
     */
    private Long parseUserId(String subject) {
        if (subject == null || subject.trim().isEmpty()) {
            throw new IllegalArgumentException("JWT subject 不能为空");
        }
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("JWT subject 必须是用户 ID", e);
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
