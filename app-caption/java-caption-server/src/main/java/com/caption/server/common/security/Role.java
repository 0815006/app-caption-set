package com.caption.server.common.security;

/** 系统角色：运维工程师 / 架构师 / 负责人 / 管理员。 */
public enum Role {
    OPS_ENGINEER,
    ARCHITECT,
    LEAD,
    ADMIN;

    /** 未知或空值回退为 OPS_ENGINEER，保证旧凭证可用且默认最小权限。 */
    public static Role from(String value) {
        if (value == null || value.isBlank()) {
            return OPS_ENGINEER;
        }
        try {
            return Role.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return OPS_ENGINEER;
        }
    }
}
