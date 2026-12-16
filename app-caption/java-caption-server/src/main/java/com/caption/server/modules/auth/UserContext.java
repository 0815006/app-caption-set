package com.caption.server.modules.auth;

/** 当前请求用户上下文（ThreadLocal 隔离，请求结束必须清理）。 */
public final class UserContext {

    public record CurrentUser(long userId, String tenantId, String username) {
    }

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser require() {
        CurrentUser user = HOLDER.get();
        if (user == null) {
            throw com.caption.server.common.exception.BizException.unauthorized("未登录");
        }
        return user;
    }

    public static void clear() {
        HOLDER.remove();
    }
}
