-- H2(MySQL 模式) 测试库结构：与 V1__init_caption_db.sql 字段对齐（去掉 MySQL 专有语法）
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name  VARCHAR(128) NOT NULL DEFAULT '',
    tenant_id     VARCHAR(64)  NOT NULL DEFAULT '',
    role          VARCHAR(32)  NOT NULL DEFAULT 'OPS_ENGINEER',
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


DROP TABLE IF EXISTS metric_definition;
CREATE TABLE metric_definition (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id      VARCHAR(64)  NOT NULL DEFAULT '',
    code           VARCHAR(64)  NOT NULL,
    name           VARCHAR(128) NOT NULL,
    dimension      VARCHAR(32)  NOT NULL DEFAULT '',
    unit           VARCHAR(32)  NOT NULL DEFAULT '',
    warn_threshold VARCHAR(64)  NOT NULL DEFAULT '',
    crit_threshold VARCHAR(64)  NOT NULL DEFAULT '',
    weight         INT          NOT NULL DEFAULT 5,
    is_mandatory   TINYINT      NOT NULL DEFAULT 0,
    prompt_hint    VARCHAR(512) NOT NULL DEFAULT '',
    sort_order     INT          NOT NULL DEFAULT 0,
    enabled        TINYINT      NOT NULL DEFAULT 1,
    create_time    BIGINT       NOT NULL DEFAULT 0,
    update_time    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_metric_definition_tenant_code UNIQUE (tenant_id, code)
);
DROP TABLE IF EXISTS business_period;
CREATE TABLE business_period (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id          VARCHAR(64)  NOT NULL DEFAULT '',
    code               VARCHAR(64)  NOT NULL,
    name               VARCHAR(128) NOT NULL,
    importance         VARCHAR(16)  NOT NULL DEFAULT '普通',
    default_multiplier DECIMAL(6,2) NOT NULL DEFAULT 1.00,
    sort_order         INT          NOT NULL DEFAULT 0,
    enabled            TINYINT      NOT NULL DEFAULT 1,
    create_time        BIGINT       NOT NULL DEFAULT 0,
    update_time        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_business_period_tenant_code UNIQUE (tenant_id, code)
);
DROP TABLE IF EXISTS file_category;
CREATE TABLE file_category (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id      VARCHAR(64)  NOT NULL DEFAULT '',
    code           VARCHAR(64)  NOT NULL,
    name           VARCHAR(128) NOT NULL,
    bound_skill_id BIGINT       NULL,
    description    VARCHAR(512) NOT NULL DEFAULT '',
    sort_order     INT          NOT NULL DEFAULT 0,
    enabled        TINYINT      NOT NULL DEFAULT 1,
    create_time    BIGINT       NOT NULL DEFAULT 0,
    update_time    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_file_category_tenant_code UNIQUE (tenant_id, code)
);
DROP TABLE IF EXISTS skill_definition;
CREATE TABLE skill_definition (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id       VARCHAR(64)  NOT NULL DEFAULT '',
    code            VARCHAR(64)  NOT NULL,
    name            VARCHAR(128) NOT NULL,
    description     VARCHAR(512) NOT NULL DEFAULT '',
    role            VARCHAR(255) NOT NULL DEFAULT '',
    template        CLOB         NOT NULL,
    current_version VARCHAR(32)  NOT NULL DEFAULT 'v1.0',
    is_builtin      TINYINT      NOT NULL DEFAULT 0,
    enabled         TINYINT      NOT NULL DEFAULT 1,
    create_time     BIGINT       NOT NULL DEFAULT 0,
    update_time     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_skill_definition_tenant_code UNIQUE (tenant_id, code)
);
DROP TABLE IF EXISTS skill_revision;
CREATE TABLE skill_revision (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    skill_id    BIGINT       NOT NULL,
    version     VARCHAR(32)  NOT NULL,
    role        VARCHAR(255) NOT NULL DEFAULT '',
    template    CLOB         NOT NULL,
    note        VARCHAR(512) NOT NULL DEFAULT '',
    created_by  BIGINT       NOT NULL DEFAULT 0,
    create_time BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uk_skill_revision_skill_version UNIQUE (skill_id, version)
);
DROP TABLE IF EXISTS model_routing;
CREATE TABLE model_routing (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id           VARCHAR(64)   NOT NULL DEFAULT '',
    name                VARCHAR(128)  NOT NULL,
    provider_label      VARCHAR(128)  NOT NULL DEFAULT '',
    model_name          VARCHAR(128)  NOT NULL,
    base_url            VARCHAR(255)  NOT NULL DEFAULT '',
    api_key_cipher      VARCHAR(1024) NOT NULL DEFAULT '',
    token_limit         INT           NOT NULL DEFAULT 128000,
    chunk_strategy      VARCHAR(255)  NOT NULL DEFAULT '',
    is_primary          TINYINT       NOT NULL DEFAULT 0,
    enabled             TINYINT       NOT NULL DEFAULT 1,
    description         VARCHAR(512)  NOT NULL DEFAULT '',
    price_input_per_1k  DECIMAL(12,6) NOT NULL DEFAULT 0,
    price_output_per_1k DECIMAL(12,6) NOT NULL DEFAULT 0,
    sort_order          INT           NOT NULL DEFAULT 0,
    create_time         BIGINT        NOT NULL DEFAULT 0,
    update_time         BIGINT        NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS model_stage_binding;
CREATE TABLE model_stage_binding (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id         VARCHAR(64) NOT NULL DEFAULT '',
    stage             VARCHAR(32) NOT NULL,
    model_id          BIGINT      NOT NULL,
    fallback_model_id BIGINT      NULL,
    retry_count       INT         NOT NULL DEFAULT 1,
    timeout_sec       INT         NOT NULL DEFAULT 120,
    create_time       BIGINT      NOT NULL DEFAULT 0,
    update_time       BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uk_model_stage_binding_tenant_stage UNIQUE (tenant_id, stage)
);
DROP TABLE IF EXISTS caption_setting;
CREATE TABLE caption_setting (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id     VARCHAR(64)   NOT NULL DEFAULT '',
    setting_key   VARCHAR(128)  NOT NULL,
    setting_value VARCHAR(2048) NOT NULL DEFAULT '',
    create_time   BIGINT        NOT NULL DEFAULT 0,
    update_time   BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_caption_setting_tenant_key UNIQUE (tenant_id, setting_key)
);
DROP TABLE IF EXISTS token_usage_record;
CREATE TABLE token_usage_record (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id         VARCHAR(64) NOT NULL DEFAULT '',
    system_id         BIGINT NULL,
    report_id         BIGINT NULL,
    session_id        VARCHAR(64) NOT NULL DEFAULT '',
    run_id            VARCHAR(64) NOT NULL DEFAULT '',
    stage             VARCHAR(32) NOT NULL DEFAULT '',
    model_name        VARCHAR(128) NOT NULL DEFAULT '',
    prompt_tokens     INT NOT NULL DEFAULT 0,
    completion_tokens INT NOT NULL DEFAULT 0,
    total_tokens      INT NOT NULL DEFAULT 0,
    cost_amount       DECIMAL(14,6) NOT NULL DEFAULT 0,
    recorded_at       BIGINT NOT NULL DEFAULT 0,
    usage_available   TINYINT NOT NULL DEFAULT 1,
    create_time       BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS alert_todo;
CREATE TABLE alert_todo (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', rule_id BIGINT NOT NULL, countdown_id BIGINT NOT NULL, system_id BIGINT NOT NULL,
 lead_day_bucket INT NOT NULL DEFAULT 0, saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0, message VARCHAR(512) NOT NULL, status VARCHAR(16) NOT NULL DEFAULT 'open',
 triggered_at BIGINT NOT NULL, closed_by BIGINT NULL, closed_at BIGINT NULL, create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT uk_alert_todo_countdown_rule UNIQUE (countdown_id, rule_id)
);
DROP TABLE IF EXISTS alert_rule;
CREATE TABLE alert_rule (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', name VARCHAR(128) NOT NULL, day_threshold INT NOT NULL,
 saturation_threshold DECIMAL(8,2) NOT NULL, require_missing_playbook TINYINT NOT NULL DEFAULT 1, enabled TINYINT NOT NULL DEFAULT 1,
 sort_order INT NOT NULL DEFAULT 0, create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS special_event_countdown;
CREATE TABLE special_event_countdown (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, event_name VARCHAR(255) NOT NULL,
 target_date BIGINT NOT NULL, target_multiplier DECIMAL(6,2) NOT NULL DEFAULT 1, predicted_saturation_pct DECIMAL(8,2) NULL, status VARCHAR(16) NULL,
 has_playbook TINYINT NOT NULL DEFAULT 0, last_evaluated_at BIGINT NULL, created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS forecast_run;
CREATE TABLE forecast_run (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, report_id BIGINT NOT NULL,
 baseline_period_id BIGINT NOT NULL, countdown_id BIGINT NULL, event_name VARCHAR(255) NOT NULL DEFAULT '', growth_mode VARCHAR(32) NOT NULL,
 growth_value DECIMAL(12,4) NOT NULL DEFAULT 0, target_tps DECIMAL(18,2) NULL, target_concurrency INT NULL, architecture_change VARCHAR(1024) NOT NULL DEFAULT '',
 scenario_float_pct DECIMAL(6,2) NOT NULL DEFAULT 20, result_json CLOB NOT NULL, confidence VARCHAR(8) NOT NULL DEFAULT 'medium',
 confidence_reason VARCHAR(512) NOT NULL DEFAULT '', assumptions CLOB NULL, status VARCHAR(16) NOT NULL DEFAULT 'success',
 session_id VARCHAR(64) NOT NULL DEFAULT '', run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS compare_run;
CREATE TABLE compare_run (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, report_id BIGINT NOT NULL,
 period_ids CLOB NOT NULL, result_json CLOB NOT NULL, markdown_report CLOB NOT NULL, status VARCHAR(16) NOT NULL DEFAULT 'success',
 session_id VARCHAR(64) NOT NULL DEFAULT '', run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS period_baseline;
CREATE TABLE period_baseline (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, period_id BIGINT NOT NULL,
 report_id BIGINT NOT NULL, period_name VARCHAR(128) NOT NULL DEFAULT '', peak_tps DECIMAL(18,4) NULL, cpu_pct DECIMAL(8,2) NULL,
 mem_pct DECIMAL(8,2) NULL, db_active_sessions DECIMAL(18,4) NULL, pool_used_pct DECIMAL(8,2) NULL, avg_rt_ms DECIMAL(18,4) NULL,
 health_score INT NULL, status VARCHAR(16) NOT NULL DEFAULT '', key_note VARCHAR(1024) NOT NULL DEFAULT '', is_current TINYINT NOT NULL DEFAULT 1,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS capacity_ledger_entry;
CREATE TABLE capacity_ledger_entry (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL, period_id BIGINT NULL,
 metric_code VARCHAR(64) NOT NULL, metric_name VARCHAR(128) NOT NULL, unit VARCHAR(32) NOT NULL DEFAULT '',
 numeric_value DECIMAL(18,4) NULL, raw_value VARCHAR(255) NOT NULL DEFAULT '', saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0,
 status VARCHAR(16) NOT NULL, report_id BIGINT NOT NULL, file_id BIGINT NULL, batch_id BIGINT NULL, evidence_note CLOB NULL,
 recorded_at BIGINT NOT NULL, create_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS report_metric_row;
CREATE TABLE report_metric_row (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, report_id BIGINT NOT NULL, code VARCHAR(64) NOT NULL, name VARCHAR(128) NOT NULL,
 unit VARCHAR(32) NOT NULL DEFAULT '', extracted_value VARCHAR(512) NOT NULL DEFAULT '', threshold_rule VARCHAR(255) NOT NULL DEFAULT '',
 saturation_pct DECIMAL(8,2) NOT NULL DEFAULT 0, status VARCHAR(16) NOT NULL, evidence_note CLOB NULL, sort_order INT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS analysis_report;
CREATE TABLE analysis_report (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL DEFAULT '', system_id BIGINT NOT NULL,
 batch_id BIGINT NULL, file_id BIGINT NULL, period_id BIGINT NULL, category_id VARCHAR(64) NOT NULL DEFAULT '',
 analysis_mode VARCHAR(32) NOT NULL, title VARCHAR(255) NOT NULL, is_baseline TINYINT NOT NULL DEFAULT 0,
 health_score INT NULL, status VARCHAR(16) NULL, headline_summary VARCHAR(1024) NOT NULL DEFAULT '',
 top_bottlenecks CLOB NULL, markdown_report CLOB NOT NULL, chunk_meta CLOB NULL, result_json CLOB NULL,
 confidence VARCHAR(8) NULL, assumptions CLOB NULL, file_version INT NULL, session_id VARCHAR(64) NOT NULL DEFAULT '',
 run_id VARCHAR(64) NOT NULL DEFAULT '', created_by BIGINT NOT NULL DEFAULT 0,
 create_time BIGINT NOT NULL DEFAULT 0, update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS ops_file_version;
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
    CONSTRAINT uk_ops_file_version_file_version UNIQUE (file_id, version)
);
DROP TABLE IF EXISTS ops_file;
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
    deleted TINYINT NOT NULL DEFAULT 0,
    uploaded_by BIGINT NOT NULL DEFAULT 0,
    uploaded_at BIGINT NOT NULL DEFAULT 0,
    create_time BIGINT NOT NULL DEFAULT 0,
    update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS ops_batch;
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
    update_time BIGINT NOT NULL DEFAULT 0
);
DROP TABLE IF EXISTS managed_system;
CREATE TABLE managed_system (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id          VARCHAR(64)   NOT NULL DEFAULT '',
    name               VARCHAR(128)  NOT NULL,
    code               VARCHAR(64)   NOT NULL,
    business_line      VARCHAR(32)   NOT NULL DEFAULT '',
    tier               VARCHAR(8)    NOT NULL DEFAULT 'P1',
    owner              VARCHAR(64)   NOT NULL DEFAULT '',
    architecture       VARCHAR(2048) NOT NULL DEFAULT '',
    health_score       INT           NOT NULL DEFAULT 0,
    status             VARCHAR(16)   NOT NULL DEFAULT 'healthy',
    bottleneck_summary VARCHAR(1024) NOT NULL DEFAULT '',
    last_analyzed_at   BIGINT        NULL,
    created_by         BIGINT        NOT NULL DEFAULT 0,
    create_time        BIGINT        NOT NULL DEFAULT 0,
    update_time        BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_managed_system_tenant_code UNIQUE (tenant_id, code)
);
DROP TABLE IF EXISTS system_metric_binding;
CREATE TABLE system_metric_binding (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    system_id   BIGINT      NOT NULL,
    metric_id   BIGINT      NOT NULL,
    tenant_id   VARCHAR(64) NOT NULL DEFAULT '',
    create_time BIGINT      NOT NULL DEFAULT 0,
    update_time BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uk_system_metric_binding_system_metric UNIQUE (system_id, metric_id)
);

-- 8) 种子：23 项通用必选指标（tenant_id='' 全局默认）
INSERT INTO metric_definition (tenant_id, code, name, dimension, unit, warn_threshold, crit_threshold, weight, is_mandatory, prompt_hint, sort_order, enabled, create_time, update_time) VALUES
('', 'OS_CPU_PEAK', 'CPU 峰值使用率', '计算资源', '%', '> 70%', '> 85%', 10, 1, 'CPU utilization, %user + %sys, 100 - %idle', 1, 1, 1735689600000, 1735689600000),
('', 'OS_LOAD_RATIO', 'System Load / 核数比', '计算资源', 'ratio', '> 0.80', '> 1.20', 8, 1, 'load average 1m/5m/15m divided by vCPU cores', 2, 1, 1735689600000, 1735689600000),
('', 'OS_MEM_USED', '物理内存使用率', '计算资源', '%', '> 75%', '> 88%', 9, 1, 'Memory usage excluding page cache/buffers', 3, 1, 1735689600000, 1735689600000),
('', 'OS_SWAP_USED', 'Swap 交换空间使用率', '计算资源', '%', '> 5%', '> 15%', 7, 1, 'Swap used %, si/so page-in page-out', 4, 1, 1735689600000, 1735689600000),
('', 'IO_DISK_USED', '磁盘空间使用率', '存储与IO', '%', '> 75%', '> 85%', 7, 1, 'df -h Use%, data volume or log filesystem', 5, 1, 1735689600000, 1735689600000),
('', 'IO_DISK_IOPS', '磁盘读写峰值 IOPS', '存储与IO', 'IOPS', '> 35,000', '> 50,000', 8, 1, 'r/s + w/s, Read/Write IOPS peak', 6, 1, 1735689600000, 1735689600000),
('', 'IO_DISK_AWAIT', '磁盘 I/O 等待时间 (await)', '存储与IO', 'ms', '> 8ms', '> 15ms', 9, 1, 'iostat await, r_await, w_await', 7, 1, 1735689600000, 1735689600000),
('', 'NET_NIC_UTIL', '网卡带宽利用率', '网络与连接', '%', '> 65%', '> 80%', 7, 1, 'rxkB/s txkB/s %ifutil NIC bandwidth', 8, 1, 1735689600000, 1735689600000),
('', 'NET_TCP_TIMEWAIT', 'TCP TIME_WAIT / 异常连接', '网络与连接', '个', '> 30,000', '> 50,000', 8, 1, 'ss -s / netstat TIME_WAIT CLOSE_WAIT ESTABLISHED', 9, 1, 1735689600000, 1735689600000),
('', 'BIZ_TPS_PEAK', '联机交易峰值 (TPS/QPS)', '业务吞吐', '笔/秒', '> 80% 压测拐点', '> 95% 压测拐点', 10, 1, 'Transactions per second, User calls/sec, QPS peak', 10, 1, 1735689600000, 1735689600000),
('', 'BIZ_RT_AVG', '交易平均响应耗时 (RT)', '业务吞吐', 'ms', '> 120ms', '> 250ms', 9, 1, 'Avg response time, P95/P99 latency', 11, 1, 1735689600000, 1735689600000),
('', 'BIZ_SUCC_RATE', '联机交易成功率', '业务吞吐', '%', '< 99.95%', '< 99.90%', 10, 1, 'Transaction success rate, HTTP 200 ratio', 12, 1, 1735689600000, 1735689600000),
('', 'DB_ACTIVE_SESSIONS', '数据库活跃会话数 (AAC)', '数据库', '个', '> 140', '> 180', 10, 1, 'Average Active Sessions, AAS, AAC, DB Time / Elapsed Time', 13, 1, 1735689600000, 1735689600000),
('', 'DB_LOCK_WAITS', '行锁/表锁等待次数', '数据库', '次/秒', '> 80', '> 150', 10, 1, 'enq: TX - row lock contention, lock waits/sec, row lock waits', 14, 1, 1735689600000, 1735689600000),
('', 'DB_REDO_SYNC_MS', 'Redo Log 同步耗时', '数据库', 'ms', '> 8ms', '> 15ms', 9, 1, 'log file sync avg wait ms, redo log write sync latency', 15, 1, 1735689600000, 1735689600000),
('', 'DB_POOL_ACTIVE', '数据库连接池活跃率', '数据库', '%', '> 75%', '> 88%', 9, 1, 'HikariCP / Druid active connections vs maxPoolSize', 16, 1, 1735689600000, 1735689600000),
('', 'GW_CONCURRENT_CONN', 'API 网关并发连接数', '网关', '个', '> 80,000', '> 110,000', 9, 1, 'Active connections on F5/Nginx/Spring Cloud Gateway', 17, 1, 1735689600000, 1735689600000),
('', 'NGX_ACCEPT_QUEUE', 'Nginx/F5 队列积压数', '网关', '个', '> 1,000', '> 2,000', 9, 1, 'Recv-Q, SYN backlog, listen queue overflow drops', 18, 1, 1735689600000, 1735689600000),
('', 'REDIS_HIT_RATE', 'Redis 缓存命中率', '中间件', '%', '< 96%', '< 92%', 8, 1, 'keyspace_hits / (keyspace_hits + keyspace_misses)', 19, 1, 1735689600000, 1735689600000),
('', 'JVM_STW_MAX', 'Full GC 单次最大停顿 (STW)', 'JVM', 'ms', '> 200ms', '> 500ms', 9, 1, 'Full GC pause time, Pause Full, STW duration ms', 20, 1, 1735689600000, 1735689600000),
('', 'JVM_OLD_GEN_PCT', 'JVM 老年代内存占比', 'JVM', '%', '> 75%', '> 85%', 8, 1, 'Old Gen / Tenured generation utilization after GC', 21, 1, 1735689600000, 1735689600000),
('', 'INS_BATCH_DURATION', '日终批处理总耗时', '批处理', '分钟', '> 70', '> 90', 10, 1, 'EOD batch total elapsed minutes, Control-M window', 22, 1, 1735689600000, 1735689600000),
('', 'MQ_CONSUMER_LAG', '消息队列 (Kafka/MQ) 堆积量', '中间件', '条', '> 50,000', '> 200,000', 8, 1, 'Kafka consumer group lag, RocketMQ diff', 23, 1, 1735689600000, 1735689600000);

-- 9) 种子：6 个业务时期
INSERT INTO business_period (tenant_id, code, name, importance, default_multiplier, sort_order, enabled, create_time, update_time) VALUES
('', 'DAILY_BASE', '日常基线', '普通', 1.00, 1, 1, 1735689600000, 1735689600000),
('', 'MONTH_END', '月末结息/清算', '重点', 1.80, 2, 1, 1735689600000, 1735689600000),
('', 'YEAR_END', '季末/年终决算', '特级保障', 2.30, 3, 1, 1735689600000, 1735689600000),
('', 'SPRING_FEST', '春节高峰', '特级保障', 2.60, 4, 1, 1735689600000, 1735689600000),
('', 'PROMO_1111', '双十一/618大促', '特级保障', 2.80, 5, 1, 1735689600000, 1735689600000),
('', 'POST_RELEASE', '重大版本发布后', '重点', 1.20, 6, 1, 1735689600000, 1735689600000);

-- 10) 种子：5 个 Skill（含 v1.0 首版 revision）
INSERT INTO skill_definition (tenant_id, code, name, description, role, template, current_version, is_builtin, enabled, create_time, update_time) VALUES
('', 'SKILL_SINGLE_FILE_ANALYSIS', '单文件/单类目深度容量体检', '针对单份 AWR、GC日志、OS巡检或压测文本提取关键指标、对齐阈值并定位根因', '拥有15年经验的国有大型商业银行生产运维容量架构师',
 '你是一名{{role}}。当前正在对银行生产系统【{{system_name}}】（重要等级：{{system_tier}}）在【{{period_tag}}】期间采集的【{{file_category}}】离线运维文本进行深度容量诊断。系统架构：{{architecture_context}}。请结合以下指标清单逐项提取并给出证据：
必选指标：
{{mandatory_metrics}}
定制指标：
{{custom_metrics}}
要求：未在文本中检出的指标必须标记 missing 且不得臆造数值；每条提取值必须给出原文证据；输出严格 JSON。',
 'v1.0', 1, 1, 1735689600000, 1735689600000),
('', 'SKILL_PERIOD_BASELINE_BUILD', '单系统特定时期综合容量画像生成', '合并同一时期下的主机、数据库、中间件及压测多源文本，生成统一容量基线画像', '银行核心系统首席容量工程专家',
 '你是{{role}}，请综合评估【{{system_name}}】（{{system_tier}}）在【{{period_tag}}】时期的跨维度监控汇总证据（包含主机、数据库、中间件及交易流水）。系统架构：{{architecture_context}}。
必选指标：
{{mandatory_metrics}}
定制指标：
{{custom_metrics}}
请输出统一容量基线画像与关键基线指标，严格 JSON。',
 'v1.0', 1, 1, 1735689600000, 1735689600000),
('', 'SKILL_MULTI_PERIOD_COMPARE', '跨时期容量与性能演变对比分析', '对比 2~4 个时期的基线指标斜率，识别业务翻倍下的非线性资源退化规律', '金融基础设施性能退化分析专家',
 '你是{{role}}。请对【{{system_name}}】（{{system_tier}}）多个历史时期的容量基线进行横向对比。系统架构：{{architecture_context}}；涉及时期：{{period_tag}}。
关注指标：
{{mandatory_metrics}}
{{custom_metrics}}
请输出非线性缩放结论与退化信号表，严格 JSON。',
 'v1.0', 1, 1, 1735689600000, 1735689600000),
('', 'SKILL_CAPACITY_FORECAST', '未来业务峰值容量推演与击穿点预测', '基于历史基线与预期交易倍率/绝对TPS，计算最先击穿组件与资源缺口', '国有大行总行级容量规划与混沌工程专家',
 '你是{{role}}。请结合【{{system_name}}】的历史基线、非线性退化特征、近期架构变更以及未来特殊事项的预期交易增量，执行量化容量推演。系统架构：{{architecture_context}}；事项时期：{{period_tag}}。
关注指标：
{{mandatory_metrics}}
{{custom_metrics}}
请输出预测分/状态、首个击穿点、指标推演表、拐点曲线、四段式应急预案、三情景（乐观/基准/悲观）、假设清单与置信度，严格 JSON。',
 'v1.0', 1, 1, 1735689600000, 1735689600000),
('', 'SKILL_EMERGENCY_PLAN', '四段式生产应急预案与止血 SOP 生成', '围绕扩容准备、限流降级、监控红线及雪崩止血生成标准变更评审预案', '银行重保指挥部应急处置总架构师',
 '你是{{role}}。针对【{{system_name}}】（{{system_tier}}）在未来重大保障期可能面临的容量瓶颈，生成可直接用于生产变更评审与演练的四段式应急预案。系统架构：{{architecture_context}}；时期：{{period_tag}}。
关注指标：
{{mandatory_metrics}}
{{custom_metrics}}
四段：T-7 扩容准备、T0 事中降级、红线阈值与动作、雪崩止血 SOP，严格 JSON。',
 'v1.0', 1, 1, 1735689600000, 1735689600000);

INSERT INTO skill_revision (skill_id, version, role, template, note, created_by, create_time)
SELECT id, 'v1.0', role, template, '初始版本', 0, 1735689600000 FROM skill_definition WHERE tenant_id = '';

-- 11) 种子：6 个文件类目（绑定单文件体检 Skill）
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'HOST_OS', '主机与基础资源监控', id, 'sar / iostat / vmstat / top / OS巡检快照', 1, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'DB_AWR', '数据库性能报告', id, 'Oracle AWR / ASH / GaussDB WDR / 慢SQL统计', 2, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'MW_JVM', '中间件与JVM快照', id, 'GC日志 / Thread Dump / Druid连接池 / Nginx队列', 3, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'LOAD_TEST', '全链路压测报告', id, '梯度压测结果、吞吐拐点与资源水位记录', 4, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'BIZ_TPS', '历史交易与运营流水', id, '分时段 TPS/QPS、交易分布及渠道并发统计', 5, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';
INSERT INTO file_category (tenant_id, code, name, bound_skill_id, description, sort_order, enabled, create_time, update_time)
SELECT '', 'INCIDENT_PM', '历史故障与应急复盘', id, '既往容量不足引发的事故复盘及根因记录', 6, 1, 1735689600000, 1735689600000 FROM skill_definition WHERE code = 'SKILL_SINGLE_FILE_ANALYSIS' AND tenant_id = '';

-- 12) 种子：系统设置默认值
INSERT INTO caption_setting (tenant_id, setting_key, setting_value, create_time, update_time) VALUES
('', 'forecast.scenario_float_pct', '20', 1735689600000, 1735689600000),
('', 'forecast.baseline_stale_days', '30', 1735689600000, 1735689600000),
('', 'model.single_run_token_budget', '0', 1735689600000, 1735689600000),
('', 'model.monthly_budget_tokens', '0', 1735689600000, 1735689600000);


