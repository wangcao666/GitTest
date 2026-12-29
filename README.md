# Spring Security + JWT 用户名 / 手机号登录鉴权

基于 **Spring Boot 2.7.18(Java 8)+ Spring Security 5.7 + JJWT 0.11.5 + MyBatis-Plus 3.5.3.1 + Redis** 的无状态登录鉴权示例,
用户数据存放在 MySQL(`vibe_coding_demo`),用户信息、账号状态与角色缓存到 Redis(有效期 1 分钟),
登录支持**用户名或手机号**两种账号,登录成功签发 JWT。

## 数据库模型

| 表名 | 说明 | 关键字段 |
|------|------|----------|
| `sys_user_info` | 用户信息表(用户主体) | `id`、`username`、`real_name`、`phone`、`email`、`enabled` |
| `sys_user_account` | 用户账号表(登录凭证) | `user_id`、`account_type`、`account`、`password`、`enabled` |
| `sys_role` | 角色表 | `role_code`、`role_name` |
| `sys_user_role` | 用户角色关联表 | `user_id`、`role_id` |

设计要点:

- **用户名归属用户信息表** `sys_user_info.username`,手机号 `sys_user_info.phone` 也属于基本信息。
- 用户账号表 `sys_user_account.account_type` 区分两种登录方式:
  - `USERNAME`:用户名登录,`account` 存用户名;
  - `PHONE`:手机号登录,`account` 存手机号。
- 同一用户可同时拥有用户名账号和手机号账号,由 `UNIQUE KEY (user_id, account_type)` 保证每种方式只有一条账号。
- `password` 为 **MD5 密文**(32 位小写十六进制),`enabled=0` 时禁止登录。
- 用户角色通过 `sys_user_role` 关联到 `sys_user_info.id`,角色编码在代码中转为 `ROLE_xxx` 权限。
- **两级禁用开关**:`sys_user_info.enabled` 为主——为 0 时该用户所有登录方式拒绝登录、现有登录态全部失效;
  `sys_user_account.enabled` 为辅——为 0 时仅在登录时拒绝该登录标识,不影响已签发的 token。

## 项目结构

```
src/main/java/com/vibecoding/demo
├── VibeCodingDemoApplication.java     # 启动类
├── cache
│   ├── UserAuthCache.java             # Redis 读写、1 分钟 TTL、异常降级
│   └── UserAuthSnapshot.java          # 鉴权快照(用户信息 + 账号状态 + 角色)
├── common
│   ├── ApiResponse.java               # 统一响应结构(ok/error,支持 ResponseCode)
│   ├── ResponseCode.java                 # 系统错误码与错误提示统一枚举
│   └── GlobalExceptionHandler.java    # 认证/校验异常 → 统一 JSON(401/403/400)
├── config
│   └── SecurityConfig.java            # Security 核心配置(放行规则、无状态、MD5 密码编码器)
├── controller
│   ├── auth
│   │   └── AuthController.java        # POST /auth/login 登录、POST /auth/refresh 刷新 token、GET /auth/me 当前用户
│   └── demo
│       └── DemoController.java        # 受保护接口(/user/profile、/admin/stats)
├── dto
│   ├── auth
│   │   ├── LoginRequest.java          # 登录参数,username 字段可传用户名或手机号
│   │   └── LoginResponse.java         # token / tokenType / expiresIn
│   └── user
│       └── UserProfileResponse.java   # 当前用户信息(基本信息 + 账号类型 + 角色)
├── entity
│   ├── role
│   │   ├── Role.java                  # sys_role
│   │   └── UserRole.java              # sys_user_role
│   └── user
│       ├── UserInfo.java              # sys_user_info
│       └── UserAccount.java           # sys_user_account
├── mapper
│   ├── role
│   │   ├── RoleMapper.java            # 含按用户查询角色编码的关联 SQL
│   │   └── UserRoleMapper.java
│   └── user
│       ├── UserInfoMapper.java
│       └── UserAccountMapper.java
├── service
│   ├── auth
│   │   ├── DbUserDetailsService.java  # 登录认证:账号→状态→密码→用户→角色;按用户 ID 加载 LoginUser
│   │   └── UserAuthService.java       # 查询用户信息/账号状态/角色,缓存未命中回源数据库
│   └── user
│       └── UserProfileService.java    # 基于同一份缓存快照返回 /auth/me
└── security
    ├── DbAuthenticationProvider.java  # 自定义登录认证:复用 DbUserDetailsService,账号表只查一次
    ├── LoginUser.java                 # UserDetails,携带用户 ID 与登录账号类型
    ├── SecurityUtils.java             # 静态工具类:获取当前用户 ID/用户名/角色
    ├── Md5PasswordEncoder.java        # MD5 密码编码器
    ├── JwtTokenProvider.java          # JWT 生成、解析、校验(subject=用户 ID)
    ├── JwtAuthenticationFilter.java   # 解析 token 后从缓存/数据库加载用户与角色装入 SecurityContext
    ├── RestAuthenticationEntryPoint.java  # 未认证 → 401 JSON
    └── RestAccessDeniedHandler.java       # 权限不足 → 403 JSON

sql
└── init.sql                           # 建库、建表、初始化演示数据
```

## 认证流程

1. **登录**:客户端 POST `/auth/login`,请求体中的 `username` 字段可传用户名或手机号:
   ```json
   {"username": "admin", "password": "admin123"}
   ```
   ```json
   {"username": "13800000002", "password": "admin123"}
   ```
   `DbUserDetailsService` **不预先判断输入类型**,直接用输入值匹配 `sys_user_account.account`:
   - 命中记录即得到账号类型(`account_type`:USERNAME / PHONE)与关联用户;
   - 若同一账号值存在多种类型的记录,优先使用启用中的账号;
   随后按顺序执行:**先校验账号标识状态,再比对密码**,密码通过后才查询用户状态与角色:
   - 账号禁用 → `2005`,只查账号表;
   - 密码错误 → `2004`,只查账号表,不再查询用户信息和角色;
   - 用户禁用 → `2006`,不再查询角色;
   - 全部通过 → 加载角色并签发 JWT。
   登录由 `DbAuthenticationProvider` 调用 `DbUserDetailsService` 完成,账号表只查询一次。
2. **签发 JWT**:JWT 的 subject 存用户 ID,`username`、`accountType`、`roles` 私有声明分别存
   用户名、登录账号类型(USERNAME / PHONE)与角色,有效期 2 小时。
3. **鉴权**:后续请求携带 `Authorization: Bearer <token>`,过滤器解析 subject 得到用户 ID、
   `accountType` 得到登录账号类型后,先读取 Redis 中的鉴权快照 `vibeCodingDemo:auth:user:{userId}`;
   命中则直接使用,未命中时查询数据库并写入缓存(**TTL 1 分钟**)。
   **以用户级启用状态为准**(`sys_user_info.enabled`):用户被禁用后现有登录态全部失效;
   账号级禁用只在登录时拦截,不影响已有 token。随后按路由规则(`hasRole`)与方法注解
   (`@PreAuthorize`)做授权,不信任 JWT 中可能已过期的 `roles` 声明。
4. **当前用户**:`GET /auth/me` 使用同一份缓存快照,返回用户信息表字段(姓名、用户名、手机号、
   邮箱)、本次登录账号类型、用户启用状态与角色编码。
5. **刷新令牌**:`POST /auth/refresh` 先清除该用户缓存、强制回源数据库加载最新角色,再重新签发 JWT,
   使 token 内的 `roles` 声明同步为数据库中的最新值。
6. **异常**:HTTP 状态码保持标准(未认证 401、权限不足 403、参数错误 400),
   业务码 `code` 使用自定义 4 位错误码区分场景(如 `2004` 用户名或密码错误),
   全部为统一 JSON 结构 `{code, message, data}`。错误码与提示统一由 `ResponseCode` 枚举管理,见下表。

## 错误码

错误码与默认提示统一在 `common/ResponseCode` 枚举中管理,所有接口返回统一结构 `{code, message, data}`。

业务码规则:成功固定 **200**;失败码为 **4 位数字,首位 1~9 为异常分类、后三位为分类内场景序号**,
每个场景全局唯一。HTTP 状态码仍按标准返回,客户端优先按 `code` 区分场景:

| 分类前缀 | 分类 | 说明 |
|----------|------|------|
| `1xxx` | 通用 / 参数 | 参数校验、请求格式错误 |
| `2xxx` | 认证 | 登录、令牌、账号状态 |
| `3xxx` | 权限 | 角色 / 访问控制 |
| `4xxx` | 业务规则 | 预留 |
| `5xxx` | 系统 | 未捕获异常等 |
| `6xxx` | 数据 / 缓存 | 预留 |
| `7xxx` | 第三方服务 | 预留 |
| `8xxx` | 限流 / 风控 | 预留 |
| `9xxx` | 其他 / 未知 | 预留 |

| 枚举 | 业务码 | HTTP | 默认提示 | 场景 |
|------|--------|------|----------|------|
| `SUCCESS` | 200 | 200 | success | 成功 |
| `BAD_REQUEST` | 1001 | 400 | 请求参数错误 | 参数校验失败(message 携带具体字段提示) |
| `UNAUTHORIZED` | 2001 | 401 | 未登录或凭证缺失,请先登录 | 未登录访问受保护资源 |
| `TOKEN_INVALID` | 2002 | 401 | 令牌无效或已过期,请重新登录 | token 非法 / 过期 / 用户不存在 |
| `AUTH_FAILED` | 2003 | 401 | 认证失败,请重新登录 | 其他认证异常兜底 |
| `USERNAME_OR_PASSWORD_ERROR` | 2004 | 401 | 用户名或密码错误 | 账号或密码错误 |
| `LOGIN_ACCOUNT_DISABLED` | 2005 | 401 | 登录账号已被禁用,请联系管理员 | 登录标识被禁用(辅开关) |
| `USER_DISABLED` | 2006 | 401 | 用户已被禁用,请联系管理员 | 用户被禁用(主开关,现有登录态失效) |
| `ACCOUNT_STATE_ABNORMAL` | 2007 | 401 | 账号状态异常 | 锁定 / 过期等状态兜底 |
| `USER_NOT_FOUND` | 2008 | 401 | 用户不存在 | 内部校验用,对外统一转为令牌无效 |
| `FORBIDDEN` | 3001 | 403 | 权限不足,无法访问该资源 | 已登录但权限不足 |
| `INTERNAL_ERROR` | 5001 | 500 | 服务器内部错误 | 未捕获异常兜底 |

新增错误场景时在 `ResponseCode` 中追加枚举项并按规则分配业务码,
使用 `ApiResponse.error(ResponseCode.XXX)` 返回;
需要动态文案(如参数校验提示)时使用 `ApiResponse.error(ResponseCode.XXX, "自定义提示")`。

## Redis 缓存与数据同步

用户登录后的每次请求都需要用户信息、账号状态和角色。为避免重复查询数据库,
`UserAuthService` 将这三类数据聚合为 `UserAuthSnapshot` 写入 Redis:

| 项目 | 说明 |
|------|------|
| 缓存 key | `vibeCodingDemo:auth:user:{userId}` |
| 缓存内容 | 用户名、姓名、手机号、邮箱、用户启用状态(`sys_user_info.enabled`)、角色编码 |
| 有效期 | **1 分钟**(固定 TTL,非滑动续期) |
| 读取策略 | Cache-Aside:先读 Redis,未命中再查数据库并回填 |
| 异常降级 | Redis 读写失败时记录告警并直接查数据库,不影响登录鉴权 |
| 密码 | 不写入缓存 |

### 角色/账号状态变更

JWT 与 Redis 快照都无法自动感知数据库变更,因此采用以下策略:

- 角色新增/撤销、用户启用/禁用后,**最多 1 分钟**随缓存 TTL 到期自动生效;
- **用户禁用为主**:`sys_user_info.enabled=0` 后,该用户所有现有登录态失效,所有登录方式拒绝登录;
- **账号禁用为辅**:`sys_user_account.enabled=0` 只在登录时校验、拒绝该登录标识的新登录,
  不影响已签发的 token(鉴权快照不含账号级状态,因此也无需清缓存);
- 需要立即生效时,在变更业务中调用缓存失效方法:

  ```java
  userAuthService.evictUser(userId);
  ```

- `POST /auth/refresh` 内部会调用 `reloadUserByUserId`,即「清除缓存 → 回源数据库 → 重新签发 token」,
  可用于角色调整后立即刷新 token 载荷;
- `JwtAuthenticationFilter` 只信任 token 中的用户 ID(`sub`),权限始终以缓存/数据库为准。

### 查看缓存

```bash
# 查看所有用户鉴权缓存
redis-cli -a 123456 keys "vibeCodingDemo:auth:user:*"

# 查看某个用户的剩余 TTL(秒)与缓存内容
redis-cli -a 123456 ttl vibeCodingDemo:auth:user:1
redis-cli -a 123456 get vibeCodingDemo:auth:user:1
```

## 在代码中获取当前用户

登录后的请求可直接通过 `SecurityUtils` 从 `SecurityContextHolder` 读取当前用户,
无需在每个 Controller 中重复写 `Authentication` 参数:

```java
// 基础信息
Long userId = SecurityUtils.getUserId();
String username = SecurityUtils.getUsername();
String accountType = SecurityUtils.getAccountType();   // 本次登录方式:USERNAME / PHONE
boolean enabled = SecurityUtils.isEnabled();           // 当前登录账号(按账号类型)是否启用

// 角色与权限
List<String> roles = SecurityUtils.getRoles();          // [USER, ADMIN]
Collection<? extends GrantedAuthority> authorities = SecurityUtils.getAuthorities();
boolean admin = SecurityUtils.isAdmin();
boolean hasAdmin = SecurityUtils.hasRole("ADMIN");      // 也支持传 ROLE_ADMIN

// 未登录时安全判断
LoginUser loginUser = SecurityUtils.getLoginUser();     // 未登录返回 null
boolean authenticated = SecurityUtils.isAuthenticated();
boolean allowed = SecurityUtils.hasRole("USER");        // 未登录返回 false

// 必须登录的场景:未登录抛出 AuthenticationCredentialsNotFoundException(统一转为 401)
LoginUser required = SecurityUtils.requireLoginUser();
```

`SecurityUtils` 位于 `com.vibecoding.demo.security` 包,可直接静态导入使用。

## 内置账号

账号由 `sql/init.sql` 初始化,每个用户都配置了用户名与手机号两种登录账号:

| 用户名 | 手机号 | 密码 | 角色 |
|--------|--------|------|------|
| `user` | `13800000001` | `user123` | USER |
| `admin` | `13800000002` | `admin123` | USER、ADMIN |

## 数据库初始化

> `sql/init.sql` 是开发环境重置脚本,会**删除并重建** `sys_user_account`、`sys_user_info`、
> `sys_role`、`sys_user_role`,并清理历史 `sys_user` 表。

```bash
# 1. 启动本地 MySQL(Windows 服务默认 MySQL84)
# 2. 执行初始化脚本
mysql -uroot -p --default-character-set=utf8mb4 -e "source sql/init.sql"

# 3. 启动本地 Redis(Windows 服务默认 Redis,端口 6379,密码 123456)
#    redis-cli -a 123456 ping  →  PONG
```

数据库、Redis、MyBatis-Plus、日志与 JWT 配置全部托管在 Nacos 配置中心,本地 `application.yml`
只保留应用端口、应用名与 Nacos 接入参数:

- Data ID:`vibeCodingDemo.yaml`
- Group:`DEFAULT_GROUP`
- 格式:YAML

修改数据库/Redis 连接或 JWT 密钥后,重启应用生效(连接池与密钥在启动时创建/注入)。

## 启动与验证

```bash
mvn spring-boot:run
```

```bash
# 1. 用户名登录获取 token
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 2. 手机号登录获取 token
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"13800000002","password":"admin123"}'

# 返回示例:
# {"code":200,"message":"success","data":{"token":"eyJhbGciOi...","tokenType":"Bearer","expiresIn":7200}}

# 3. 携带 token 访问受保护接口
curl http://localhost:8080/auth/me -H "Authorization: Bearer <token>"
curl http://localhost:8080/user/profile -H "Authorization: Bearer <token>"
curl http://localhost:8080/admin/stats -H "Authorization: Bearer <token>"   # 仅 admin

# 4. 刷新 token(角色调整后同步 token 载荷中的 roles)
curl -X POST http://localhost:8080/auth/refresh -H "Authorization: Bearer <token>"

# /auth/me 返回示例:
# {"code":200,"message":"success","data":{"userId":2,"username":"admin","realName":"管理员",
#  "phone":"13800000002","email":"admin@example.com","accountType":"USERNAME","enabled":true,
#  "roles":["USER","ADMIN"]}}

# 5. 异常场景
curl http://localhost:8080/user/profile        # 未带 token → 401 未登录
curl http://localhost:8080/admin/stats -H "Authorization: Bearer <user的token>"  # → 403 权限不足
curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"bad"}'   # → 401 用户名或密码错误
```

运行集成测试(需要先执行 `sql/init.sql`,并启动 Nacos、MySQL、Redis):

```bash
mvn test
```

其中 `userAuthSnapshotIsCachedForOneMinute` 会校验 Redis 缓存 key 存在且 TTL 不超过 60 秒。

## 新增用户 / 账号

1. 向 `sys_user_info` 写入用户基本信息(用户名、姓名、手机号、邮箱)。
2. 按登录方式向 `sys_user_account` 写入账号:
   - 用户名登录:`account_type='USERNAME'`,`account` 为用户名;
   - 手机号登录:`account_type='PHONE'`,`account` 为手机号。
3. 密码列保存 MD5 密文,可在 SQL 中生成:
   ```sql
   SELECT MD5('明文密码');
   ```
   Java 代码中生成:
   ```java
   DigestUtils.md5DigestAsHex("明文密码".getBytes(StandardCharsets.UTF_8));
   ```
4. 在 `sys_user_role` 中关联角色;角色需先存在于 `sys_role`。

> 注意:`sys_user_info.username` / `phone` 修改后,需要同步更新 `sys_user_account.account`
> 中对应的登录账号,避免用户信息与登录凭证不一致。

MD5 无盐值且计算速度快,**仅用于教学/演示**。生产环境请改用 BCrypt、Argon2 等慢哈希算法。

## 查看 SQL 日志

Nacos 配置 `vibeCodingDemo.yaml` 已把 Mapper 包日志级别设为 DEBUG:

```yaml
logging:
  level:
    com.vibecoding.demo.mapper: debug
```

启动/调试应用后,控制台会输出 MyBatis 执行的 SQL、参数和结果行数。
缓存命中时不会输出这些 SQL;缓存过期或调用 `evictUser` 后会重新查询数据库:

```text
==>  Preparing: SELECT id,user_id,account_type,account,password,enabled,created_at,updated_at
                 FROM sys_user_account WHERE (account_type = ? AND account = ?)
==> Parameters: USERNAME(String), admin(String)
<==      Total: 1
==>  Preparing: SELECT r.role_code FROM sys_role r
                 INNER JOIN sys_user_role ur ON ur.role_id = r.id
                 WHERE ur.user_id = ? ORDER BY r.id
==> Parameters: 2(Long)
<==      Total: 2
```

## Nacos 服务注册与配置中心

项目已接入 Nacos(`D:\IdeaProjects_2026.1\nacos-server\nacos`,版本 2.4.3,单机模式)。

版本对应关系:Spring Boot 2.7.18 ↔ Spring Cloud 2021.0.5 ↔ Spring Cloud Alibaba 2021.0.6.0。

### 启动步骤

```bash
# 1. 启动 Nacos(单机模式,占用 8848 控制台端口 + 9848 gRPC 端口)
D:\IdeaProjects_2026.1\nacos-server\nacos\bin\startup.cmd -m standalone

# 2. 启动本项目
mvn spring-boot:run
```

启动后访问 [http://127.0.0.1:8848/nacos](http://127.0.0.1:8848/nacos)(默认账号/密码均为 `nacos`),
在"服务管理 → 服务列表"可以看到 `vibeCodingDemo` 已注册。

### 项目内配置

- `pom.xml`:引入 `spring-cloud-starter-alibaba-nacos-discovery`(服务注册发现)、
  `spring-cloud-starter-alibaba-nacos-config`(配置中心)与 `spring-boot-starter-data-redis`(缓存),
  版本由 Spring Boot / 两个 BOM 管理。
- `application.yml`:`spring.cloud.nacos.server-addr=127.0.0.1:8848`;
  `spring.config.import=optional:nacos:vibeCodingDemo.yaml`
  (`optional:` 表示 Nacos 未启动时应用仍可正常启动)。

### 配置中心用法

数据源、Redis、MyBatis-Plus、日志与 JWT 配置已发布到 Nacos(同一个 Data ID):

- Data ID:`vibeCodingDemo.yaml`
- Group:`DEFAULT_GROUP`
- 内容:

```yaml
spring:
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://127.0.0.1:3306/vibe_coding_demo?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai
    username: root
    password: "123456"

  redis:
    host: 127.0.0.1
    port: 6379
    password: "123456"
    database: 0
    timeout: 3000ms

# MyBatis-Plus: map snake_case columns to camelCase properties
mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
  global-config:
    banner: false

# Dev logging: print Mapper SQL, parameters and result row counts
logging:
  level:
    com.vibecoding.demo.mapper: debug

# JWT: HS256 requires a key of at least 32 bytes
jwt:
  secret: vibecoding-demo-jwt-secret-key-please-change-in-production-0123456789
  # token lifetime: 2 hours (milliseconds)
  expiration-ms: 7200000
```

在控制台"配置管理 → 配置列表"中编辑并发布后,应用会自动拉取变更;
数据库/Redis 连接与 JWT 密钥需重启应用生效,日志级别可动态刷新。

> 注意:Spring Cloud Alibaba 2021.0.6.0 在 Windows 下解析 Nacos YAML 时使用平台默认编码,
> 配置内容中的**中文注释**会导致 `MalformedInputException`。请保持该配置为纯 ASCII,
> 或启动时加 `-Dfile.encoding=UTF-8`。

生产环境请将 `server-addr`、命名空间、数据库/JWT 密钥等参数放入环境变量或密钥管理系统,
并开启 Nacos 鉴权。
