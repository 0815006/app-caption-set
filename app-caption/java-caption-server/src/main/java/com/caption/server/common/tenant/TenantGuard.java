package com.caption.server.common.tenant;

import com.caption.server.common.exception.BizException;
import com.caption.server.modules.auth.UserContext;

/** 租户隔离校验：跨租户访问一律按资源不存在处理（404），不泄露存在性。 */
public final class TenantGuard {

    private TenantGuard() {
    }

    public static void requireSameTenant(String resourceTenantId, UserContext.CurrentUser user) {
        if (resourceTenantId == null || user == null
                || !resourceTenantId.equals(user.tenantId())) {
            throw BizException.notFound("资源不存在");
        }
    }
}
