-- V1: caption_db 初始表结构（MySQL 8.4，时间统一 UTC 毫秒时间戳 BIGINT，布尔 TINYINT(1)）
CREATE TABLE sys_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(128) NOT NULL DEFAULT '',
    tenant_id     VARCHAR(64)  NOT NULL DEFAULT '',
    enabled       TINYINT(1)   NOT NULL DEFAULT 1,
    create_time   BIGINT       NOT NULL,
    update_time   BIGINT       NOT NULL,
    UNIQUE INDEX idx_sys_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE caption_session_ref (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id  VARCHAR(64)  NOT NULL,
    user_id     BIGINT       NOT NULL,
    tenant_id   VARCHAR(64)  NOT NULL DEFAULT '',
    title       VARCHAR(255) NOT NULL DEFAULT '',
    last_run_id VARCHAR(64)  NOT NULL DEFAULT '',
    create_time BIGINT       NOT NULL,
    update_time BIGINT       NOT NULL,
    UNIQUE INDEX idx_caption_session_ref_session_id (session_id),
    INDEX idx_caption_session_ref_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE caption_audit_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT       NOT NULL,
    action         VARCHAR(64)  NOT NULL,
    target_type    VARCHAR(64)  NOT NULL DEFAULT '',
    target_id      VARCHAR(64)  NOT NULL DEFAULT '',
    session_id     VARCHAR(64)  NOT NULL DEFAULT '',
    run_id         VARCHAR(64)  NOT NULL DEFAULT '',
    result_status  VARCHAR(32)  NOT NULL DEFAULT '',
    detail_summary VARCHAR(1024) NOT NULL DEFAULT '',
    create_time    BIGINT       NOT NULL,
    INDEX idx_caption_audit_log_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
