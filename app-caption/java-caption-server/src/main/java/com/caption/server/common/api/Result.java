package com.caption.server.common.api;

import com.caption.server.common.time.UtcClock;
import lombok.Data;

/** 统一响应体：code=0 成功；timestamp 为 UTC 毫秒时间戳。 */
@Data
public class Result<T> {

    private int code;
    private String message;
    private T data;
    private long timestamp;

    public static <T> Result<T> ok(T data) {
        Result<T> result = new Result<>();
        result.code = ErrorCode.OK.getCode();
        result.message = ErrorCode.OK.getMessage();
        result.data = data;
        result.timestamp = UtcClock.nowMs();
        return result;
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        Result<T> result = new Result<>();
        result.code = errorCode.getCode();
        result.message = message != null ? message : errorCode.getMessage();
        result.timestamp = UtcClock.nowMs();
        return result;
    }
}
