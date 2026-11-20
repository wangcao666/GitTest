# Spring Security + JWT 账号密码登录鉴权

基于 **Spring Boot 2.7.18(Java 8)+ Spring Security 5.7 + JJWT 0.11.5** 的无状态登录鉴权示例,
用户数据存放在内存中,登录成功签发 JWT,后续请求携带 `Bearer Token` 完成鉴权。

## 项目结构

```
src/main/java/com/matebook/project
├── SecurityJwtApplication.java        # 启动类
├── common
│   ├── ApiResponse.java               # 统一响应结构
│   └── GlobalExceptionHandler.java    # 认证/校验异常 → 统一 JSON(401/403/400)
├── config
│   └── SecurityConfig.java            # Security 核心配置(放行规则、无状态、密码加密、内存用户)
├── controller
│   ├── AuthController.java            # POST /auth/login 登录、GET /auth/me 当前用户
│   └── DemoController.java            # 受保护接口(/user/profile、/admin/stats)
├── dto
│   ├── LoginRequest.java              # 登录请求参数(带 @NotBlank 校验)
│   └── LoginResponse.java             # token / tokenType / expiresIn
└── security
    ├── JwtTokenProvider.java          # JWT 生成、解析、校验
    ├── JwtAuthenticationFilter.java   # 解析 Authorization: Bearer xxx 装入 SecurityContext
    ├── RestAuthenticationEntryPoint.java  # 未认证 → 401 JSON
    └── RestAccessDeniedHandler.java       # 权限不足 → 403 JSON
```

## 认证流程

1. **登录**:客户端 POST `/auth/login` 提交账号密码 →
   `AuthenticationManager` 从内存 `UserDetailsService` 查用户、`BCryptPasswordEncoder` 比对密码 →
   校验通过后 `JwtTokenProvider` 签发 JWT(含用户名与角色,有效期 2 小时)。
2. **鉴权**:后续请求携带 `Authorization: Bearer <token>` →
   `JwtAuthenticationFilter` 解析校验 token,还原出用户与角色放入 `SecurityContext` →
   按路由规则(`hasRole`)与方法注解(`@PreAuthorize`)做授权。
3. **异常**:未认证返回 401、权限不足返回 403、密码错误返回 401(`用户名或密码错误`),
   全部为统一 JSON 结构 `{code, message, data}`。

## 内置账号

| 用户名  | 密码      | 角色           |
|---------|-----------|----------------|
| `user`  | `user123` | USER           |
| `admin` | `admin123`| USER、ADMIN    |

## 启动与验证

```bash
mvn spring-boot:run
```

```bash
# 1. 登录获取 token
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 返回示例:
# {"code":0,"message":"success","data":{"token":"eyJhbGciOi...","tokenType":"Bearer","expiresIn":7200}}

# 2. 携带 token 访问受保护接口
curl http://localhost:8080/auth/me -H "Authorization: Bearer <token>"
curl http://localhost:8080/user/profile -H "Authorization: Bearer <token>"
curl http://localhost:8080/admin/stats -H "Authorization: Bearer <token>"   # 仅 admin

# 3. 异常场景
curl http://localhost:8080/user/profile        # 未带 token → 401 未登录
curl http://localhost:8080/admin/stats -H "Authorization: Bearer <user的token>"  # → 403 权限不足
curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"bad"}'   # → 401 用户名或密码错误
```

运行集成测试:

```bash
mvn test
```

## 接入数据库的关键改动点

当前用户来自 `SecurityConfig#userDetailsService`(内存)。接数据库时只需实现
`UserDetailsService` 的 `loadUserByUsername`,从库里查用户并组装 `org.springframework.security.core.userdetails.User`
(密码放 BCrypt 密文,角色放 `ROLE_XXX` 权限),其余流程不变。
