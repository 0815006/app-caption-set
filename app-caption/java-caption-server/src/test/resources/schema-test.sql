-- H2(MySQL 模式) 测试库结构：与 V1__init_caption_db.sql 字段对齐（去掉 MySQL 专有语法）
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(128) NOT NULL DEFAULT '',
    tenant_id     VARCHAR(64)  NOT NULL DEFAULT '',
    enabled       TINYINT      NOT NULL DEFAULT 1,
    create_time   BIGINT       NOT NULL,
    update_time   BIGINT       NOT NULL
);

DROP TABLE IF EXISTS caption_session_ref;
CREATE TABLE caption_session_ref (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id  VARCHAR(64)  NOT NULL UNIQUE,
    user_id     BIGINT       NOT NULL,
    tenant_id   VARCHAR(64)  NOT NULL DEFAULT '',
    title       VARCHAR(255) NOT NULL DEFAULT '',
    last_run_id VARCHAR(64)  NOT NULL DEFAULT '',
    create_time BIGINT       NOT NULL,
    update_time BIGINT       NOT NULL
);

DROP TABLE IF EXISTS caption_audit_log;
CREATE TABLE caption_audit_log (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        BIGINT        NOT NULL,
    action         VARCHAR(64)   NOT NULL,
    target_type    VARCHAR(64)   NOT NULL DEFAULT '',
    target_id      VARCHAR(64)   NOT NULL DEFAULT '',
    session_id     VARCHAR(64)   NOT NULL DEFAULT '',
    run_id         VARCHAR(64)   NOT NULL DEFAULT '',
    result_status  VARCHAR(32)   NOT NULL DEFAULT '',
    detail_summary VARCHAR(1024) NOT NULL DEFAULT '',
    create_time    BIGINT        NOT NULL
);
