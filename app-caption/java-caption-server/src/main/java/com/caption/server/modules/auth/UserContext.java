package com.caption.server.modules.auth;

import com.caption.server.common.security.Role;

/** 当前请求用户上下文（ThreadLocal 隔离，请求结束必须清理）。 */
public final class UserContext {

    public record CurrentUser(long userId, String tenantId, String username, Role role) {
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

    public static CurrentUser requireRole(Role... allowed) {
        CurrentUser user = require();
        for (Role role : allowed) {
            if (role == user.role()) {
                return user;
            }
        }
        throw com.caption.server.common.exception.BizException.forbidden("无权访问该资源");
    }

    public static void clear() {
        HOLDER.remove();
    }
}
