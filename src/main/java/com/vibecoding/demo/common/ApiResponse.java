package com.vibecoding.demo.common;

/**
 * @description: 统一响应结构
 */
public class ApiResponse<T> {

    /** 业务码:200 成功;失败码为 4 位自定义码(首位 1~9 为异常分类,后三位为场景序号),规则见 {@link ResponseCode} */
    private int code;
    private String message;
    private T data;

    public ApiResponse() {
    }

    public ApiResponse(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ResponseCode.SUCCESS.getCode(), ResponseCode.SUCCESS.getMessage(), data);
    }

    /**
     * 使用枚举中的默认提示返回错误
     */
    public static <T> ApiResponse<T> error(ResponseCode responseCode) {
        return error(responseCode.getCode(), responseCode.getMessage());
    }

    /**
     * 使用枚举中的错误码,但以自定义文案返回(如参数校验的动态提示)
     */
    public static <T> ApiResponse<T> error(ResponseCode responseCode, String customMessage) {
        return error(responseCode.getCode(), customMessage);
    }

    public static <T> ApiResponse<T> error(int code, String message) {
        return new ApiResponse<>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }
}
