package com.caption.server.common.api;

/** 统一错误码枚举。 */
public enum ErrorCode {
    OK(0, "成功"),
    BAD_REQUEST(40000, "请求参数错误"),
    UNAUTHORIZED(40100, "未登录或凭证失效"),
    FORBIDDEN(40300, "无权访问"),
    NOT_FOUND(40400, "资源不存在"),
    CONFLICT(40900, "资源状态冲突"),
    PAYLOAD_TOO_LARGE(41300, "请求体过大"),
    UNSUPPORTED_MEDIA_TYPE(41500, "不支持的文件类型"),
    TOO_MANY_REQUESTS(42900, "请求过于频繁"),
    UPSTREAM_ERROR(50200, "智能体核心服务异常"),
    SECRET_KEY_MISSING(50001, "模型密钥主密钥未配置"),
    INTERNAL_ERROR(50000, "服务内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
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
