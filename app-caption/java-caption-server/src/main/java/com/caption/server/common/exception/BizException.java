package com.caption.server.common.exception;

import com.caption.server.common.api.ErrorCode;
import lombok.Getter;

/** 业务异常：携带统一错误码与 HTTP 状态。 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;
    private final int httpStatus;

    public BizException(ErrorCode errorCode, String message, int httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
    }

    public static BizException unauthorized(String message) {
        return new BizException(ErrorCode.UNAUTHORIZED, message, 401);
    }

    public static BizException forbidden(String message) {
        return new BizException(ErrorCode.FORBIDDEN, message, 403);
    }

    public static BizException notFound(String message) {
        return new BizException(ErrorCode.NOT_FOUND, message, 404);
    }

    public static BizException upstream(String message) {
        return new BizException(ErrorCode.UPSTREAM_ERROR, message, 502);
    }

    public static BizException badRequest(String message) {
        return new BizException(ErrorCode.BAD_REQUEST, message, 400);
    }

    public static BizException conflict(String message) {
        return new BizException(ErrorCode.CONFLICT, message, 409);
    }

    public static BizException tooManyRequests(String message) {
        return new BizException(ErrorCode.TOO_MANY_REQUESTS, message, 429);
    }

    public static BizException payloadTooLarge(String message) {
        return new BizException(ErrorCode.PAYLOAD_TOO_LARGE, message, 413);
    }

    public static BizException unsupportedMediaType(String message) {
        return new BizException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, message, 415);
    }
}
