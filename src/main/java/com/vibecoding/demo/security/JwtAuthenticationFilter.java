package com.vibecoding.demo.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vibecoding.demo.common.ApiResponse;
import com.vibecoding.demo.common.ResponseCode;
import com.vibecoding.demo.service.auth.DbUserDetailsService;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * @description: 从请求头解析 Bearer Token,并按缓存/数据库中的最新状态装入 SecurityContext
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final DbUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider,
                                   DbUserDetailsService userDetailsService,
                                   ObjectMapper objectMapper) {
        this.tokenProvider = tokenProvider;
        this.userDetailsService = userDetailsService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);

        if (StringUtils.hasText(token)) {
            try {
                Authentication tokenAuthentication = tokenProvider.getAuthentication(token);
                LoginUser tokenUser = (LoginUser) tokenAuthentication.getPrincipal();

                // 关键点:不信任 JWT 中可能已过期的 roles 声明;
                // 优先读取 Redis 鉴权快照(1 分钟),未命中时回源数据库,
                // 账号启用状态按 token 中的登录账号类型判断
                LoginUser loginUser = userDetailsService.loadUserByUserId(
                        tokenUser.getUserId(), tokenUser.getAccountType());
                if (!loginUser.isEnabled()) {
                    writeUnauthorized(response, ResponseCode.USER_DISABLED);
                    return;
                }

                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        loginUser, token, loginUser.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
                // 令牌无效、过期或用户不存在:清空上下文,直接返回 401
                SecurityContextHolder.clearContext();
                writeUnauthorized(response, ResponseCode.TOKEN_INVALID);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 从 Authorization: Bearer xxx 中提取 token
     */
    private String resolveToken(HttpServletRequest request) {
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }
        return null;
    }

    private void writeUnauthorized(HttpServletResponse response, ResponseCode responseCode) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(responseCode));
    }
}
