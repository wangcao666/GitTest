package com.vibecoding.demo.common;

/**
 * @description: 系统错误码与错误提示统一枚举
 * <p>
 * 业务码规则:成功固定 <b>200</b>;失败码为 4 位数字,<b>首位为 1~9 的异常分类</b>,
 * 后三位为同一分类下的场景序号,保证每个场景的错误码全局唯一,
 * 例如 {@code 2004} = 认证类(2)中的「用户名或密码错误」。
 * <p>
 * 异常分类:
 * <ul>
 *     <li>1xxx:通用 / 参数校验</li>
 *     <li>2xxx:认证(登录、令牌、账号状态)</li>
 *     <li>3xxx:权限(角色 / 访问控制)</li>
 *     <li>4xxx:业务规则(预留)</li>
 *     <li>5xxx:系统(未捕获异常等)</li>
 *     <li>6xxx:数据 / 缓存(预留)</li>
 *     <li>7xxx:第三方服务(预留)</li>
 *     <li>8xxx:限流 / 风控(预留)</li>
 *     <li>9xxx:其他 / 未知(预留)</li>
 * </ul>
 * <p>
 * HTTP 状态码仍按标准返回(由 {@code @ResponseStatus} / 过滤器设置),
 * 客户端优先按业务码 code 区分场景,按 HTTP 状态码兜底。
 * message 为面向客户端的默认提示,可通过 {@code ApiResponse#error(ResponseCode, String)}
 * 使用自定义文案覆盖(如参数校验的动态提示)。
 */
public enum ResponseCode {

    /** 成功 */
    SUCCESS(200, "成功"),

    /** 1xxx 通用类:请求参数校验失败 */
    BAD_REQUEST(1001, "请求参数错误"),

    /** 2xxx 认证类:未登录访问受保护资源 */
    UNAUTHORIZED(2001, "未登录或凭证缺失,请先登录"),

    /** 2xxx 认证类:令牌无效 / 过期 / 用户不存在 */
    TOKEN_INVALID(2002, "令牌无效或已过期,请重新登录"),

    /** 2xxx 认证类:认证失败兜底 */
    AUTH_FAILED(2003, "认证失败,请重新登录"),

    /** 2xxx 认证类:账号或密码错误 */
    USERNAME_OR_PASSWORD_ERROR(2004, "用户名或密码错误"),

    /** 2xxx 认证类:登录标识(账号)被禁用 */
    LOGIN_ACCOUNT_DISABLED(2005, "登录账号已被禁用,请联系管理员"),

    /** 2xxx 认证类:用户被禁用,所有登录方式拒绝,现有登录态失效 */
    USER_DISABLED(2006, "用户已被禁用,请联系管理员"),

    /** 2xxx 认证类:账号状态异常(锁定 / 过期等) */
    ACCOUNT_STATE_ABNORMAL(2007, "账号状态异常"),

    /** 2xxx 认证类:用户不存在(内部校验用,对外统一转为令牌无效) */
    USER_NOT_FOUND(2008, "用户不存在"),

    /** 3xxx 权限类:已登录但权限不足 */
    FORBIDDEN(3001, "权限不足,无法访问该资源"),

    /** 5xxx 系统类:服务器内部错误 */
    INTERNAL_ERROR(5001, "服务器内部错误");

    private final int code;
    private final String message;

    ResponseCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
