package com.caption.server.common.time;

/** 统一时钟：全工程时间字段一律 UTC 毫秒时间戳。 */
public final class UtcClock {

    private UtcClock() {
    }

    public static long nowMs() {
        return System.currentTimeMillis();
    }
}
