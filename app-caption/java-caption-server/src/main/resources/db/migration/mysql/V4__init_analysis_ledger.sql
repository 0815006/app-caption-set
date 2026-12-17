-- V4: 分析报告、指标明细、容量台账与时期基线
CREATE TABLE analysis_report (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL,
 batch_id BIGINT NULL, file_id BIGINT NULL, period_id BIGINT NULL, category_id VARCHAR(64) NOT NULL DEFAULT '',
 analysis_mode VARCHAR(32) NOT NULL, title VARCHAR(255) NOT NULL, is_baseline TINYINT(1) NOT NULL DEFAULT 0,
 health_score INT NULL, status VARCHAR(16) NULL, headline_summary VARCHAR(1024) NOT NULL DEFAULT '',
 top_bottlenecks TEXT NULL, markdown_report MEDIUMTEXT NOT NULL, chunk_meta TEXT NULL, result_json MEDIUMTEXT NULL,
 confidence VARCHAR(8) NULL, assumptions TEXT NULL, file_version INT NULL, session_id VARCHAR(64) NOT NULL DEFAULT '',
 run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0,
 INDEX idx_analysis_report_tenant_system_period (tenant_id, system_id, period_id),
 INDEX idx_analysis_report_file_id (file_id), INDEX idx_analysis_report_mode (analysis_mode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE report_metric_row (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, report_id BIGINT NOT NULL, code VARCHAR(64) NOT NULL, name VARCHAR(128) NOT NULL,
 unit VARCHAR(32) NOT NULL DEFAULT '', extracted_value VARCHAR(512) NOT NULL DEFAULT '', threshold_rule VARCHAR(255) NOT NULL DEFAULT '',
 saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0, status VARCHAR(16) NOT NULL, evidence_note TEXT NULL, sort_order INT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0, INDEX idx_report_metric_row_report_id (report_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE capacity_ledger_entry (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, period_id BIGINT NULL,
 metric_code VARCHAR(64) NOT NULL, metric_name VARCHAR(128) NOT NULL, unit VARCHAR(32) NOT NULL DEFAULT '',
 numeric_value DECIMAL(18,4) NULL, raw_value VARCHAR(255) NOT NULL DEFAULT '', saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0,
 status VARCHAR(16) NOT NULL, report_id BIGINT NOT NULL, file_id BIGINT NULL, batch_id BIGINT NULL, evidence_note TEXT NULL,
 recorded_at BIGINT NOT NULL, create_time BIGINT NOT NULL DEFAULT 0,
 INDEX idx_capacity_ledger_tenant_metric_time (tenant_id, system_id, metric_code, recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE period_baseline (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, period_id BIGINT NOT NULL,
 report_id BIGINT NOT NULL, period_name VARCHAR(128) NOT NULL DEFAULT '', peak_tps DECIMAL(18,4) NULL, cpu_pct DECIMAL(8,2) NULL,
 mem_pct DECIMAL(8,2) NULL, db_active_sessions DECIMAL(18,4) NULL, pool_used_pct DECIMAL(8,2) NULL, avg_rt_ms DECIMAL(18,4) NULL,
 health_score INT NULL, status VARCHAR(16) NOT NULL DEFAULT '', key_note VARCHAR(1024) NOT NULL DEFAULT '', is_current TINYINT(1) NOT NULL DEFAULT 1,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0,
 INDEX idx_period_baseline_current (tenant_id, system_id, period_id, is_current)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
