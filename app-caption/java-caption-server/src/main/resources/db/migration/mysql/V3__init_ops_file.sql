-- V3: 维护批次、运维文件与不可变版本
CREATE TABLE ops_batch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL DEFAULT '',
    system_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    period_id BIGINT NULL,
    capture_window VARCHAR(255) NOT NULL DEFAULT '',
    operator_name VARCHAR(128) NOT NULL DEFAULT '',
    remark VARCHAR(1024) NOT NULL DEFAULT '',
    created_by BIGINT NOT NULL DEFAULT 0,
    create_time BIGINT NOT NULL DEFAULT 0,
    update_time BIGINT NOT NULL DEFAULT 0,
    INDEX idx_ops_batch_tenant_system (tenant_id, system_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ops_file (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL DEFAULT '',
    system_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    safe_name VARCHAR(255) NOT NULL DEFAULT '',
    category_id BIGINT NULL,
    period_id BIGINT NULL,
    capture_window VARCHAR(255) NOT NULL DEFAULT '',
    remark VARCHAR(1024) NOT NULL DEFAULT '',
    storage_path VARCHAR(1024) NOT NULL DEFAULT '',
    size_bytes BIGINT NOT NULL DEFAULT 0,
    checksum_sha256 CHAR(64) NOT NULL DEFAULT '',
    content_type VARCHAR(128) NOT NULL DEFAULT '',
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(16) NOT NULL DEFAULT 'pending',
    error_msg VARCHAR(1024) NOT NULL DEFAULT '',
    analysis_id BIGINT NULL,
    current_run_id VARCHAR(64) NULL,
    current_session_id VARCHAR(64) NULL,
    source_type VARCHAR(16) NOT NULL DEFAULT 'upload',
    source_file_id BIGINT NULL,
    deleted TINYINT(1) NOT NULL DEFAULT 0,
    uploaded_by BIGINT NOT NULL DEFAULT 0,
    uploaded_at BIGINT NOT NULL DEFAULT 0,
    create_time BIGINT NOT NULL DEFAULT 0,
    update_time BIGINT NOT NULL DEFAULT 0,
    INDEX idx_ops_file_batch_id (batch_id),
    INDEX idx_ops_file_system_id (system_id),
    INDEX idx_ops_file_tenant_status (tenant_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ops_file_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_id BIGINT NOT NULL,
    version INT NOT NULL,
    storage_path VARCHAR(1024) NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    checksum_sha256 CHAR(64) NOT NULL DEFAULT '',
    note VARCHAR(512) NOT NULL DEFAULT '',
    created_by BIGINT NOT NULL DEFAULT 0,
    create_time BIGINT NOT NULL DEFAULT 0,
    UNIQUE INDEX idx_ops_file_version_file_version (file_id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
