-- V5: 对比、容量推演、倒计时、预警规则/待办与 Token 用量
CREATE TABLE compare_run (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, report_id BIGINT NOT NULL,
 period_ids TEXT NOT NULL, result_json MEDIUMTEXT NOT NULL, markdown_report MEDIUMTEXT NOT NULL, status VARCHAR(16) NOT NULL DEFAULT 'success',
 session_id VARCHAR(64) NOT NULL DEFAULT '', run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0, INDEX idx_compare_run_tenant_system (tenant_id, system_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE forecast_run (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, report_id BIGINT NOT NULL,
 baseline_period_id BIGINT NOT NULL, countdown_id BIGINT NULL, event_name VARCHAR(255) NOT NULL DEFAULT '', growth_mode VARCHAR(32) NOT NULL,
 growth_value DECIMAL(12,4) NOT NULL DEFAULT 0, target_tps DECIMAL(18,2) NULL, target_concurrency INT NULL, architecture_change VARCHAR(1024) NOT NULL DEFAULT '',
 scenario_float_pct DECIMAL(6,2) NOT NULL DEFAULT 20, result_json MEDIUMTEXT NOT NULL, confidence VARCHAR(8) NOT NULL DEFAULT 'medium',
 confidence_reason VARCHAR(512) NOT NULL DEFAULT '', assumptions TEXT NULL, status VARCHAR(16) NOT NULL DEFAULT 'success',
 session_id VARCHAR(64) NOT NULL DEFAULT '', run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0, INDEX idx_forecast_run_tenant_system (tenant_id, system_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE special_event_countdown (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, event_name VARCHAR(255) NOT NULL,
 target_date BIGINT NOT NULL, target_multiplier DECIMAL(6,2) NOT NULL DEFAULT 1, predicted_saturation_pct DECIMAL(8,2) NULL, status VARCHAR(16) NULL,
 has_playbook TINYINT(1) NOT NULL DEFAULT 0, last_evaluated_at BIGINT NULL, created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0, INDEX idx_special_event_tenant_system (tenant_id, system_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE alert_rule (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', name VARCHAR(128) NOT NULL, day_threshold INT NOT NULL,
 saturation_threshold DECIMAL(8,2) NOT NULL, require_missing_playbook TINYINT(1) NOT NULL DEFAULT 1, enabled TINYINT(1) NOT NULL DEFAULT 1,
 sort_order INT NOT NULL DEFAULT 0, create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE alert_todo (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', rule_id BIGINT NOT NULL, countdown_id BIGINT NOT NULL, system_id BIGINT NOT NULL,
 lead_day_bucket INT NOT NULL DEFAULT 0, saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0, message VARCHAR(512) NOT NULL, status VARCHAR(16) NOT NULL DEFAULT 'open',
 triggered_at BIGINT NOT NULL, closed_by BIGINT NULL, closed_at BIGINT NULL, create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0,
 UNIQUE INDEX idx_alert_todo_countdown_rule (countdown_id, rule_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE token_usage_record (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NULL, report_id BIGINT NULL,
 session_id VARCHAR(64) NOT NULL DEFAULT '', run_id VARCHAR(64) NOT NULL DEFAULT '', stage VARCHAR(32) NOT NULL DEFAULT '',
 model_name VARCHAR(128) NOT NULL DEFAULT '', prompt_tokens INT NOT NULL DEFAULT 0, completion_tokens INT NOT NULL DEFAULT 0,
 total_tokens INT NOT NULL DEFAULT 0, cost_amount DECIMAL(14,6) NOT NULL DEFAULT 0, recorded_at BIGINT NOT NULL DEFAULT 0,
 usage_available TINYINT(1) NOT NULL DEFAULT 1, create_time BIGINT NOT NULL DEFAULT 0,
 INDEX idx_token_usage_tenant_time (tenant_id, recorded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
