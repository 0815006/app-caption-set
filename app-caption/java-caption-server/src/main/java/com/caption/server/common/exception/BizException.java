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
}
