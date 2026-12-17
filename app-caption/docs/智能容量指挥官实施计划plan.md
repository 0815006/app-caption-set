# 智能容量指挥官 实施计划

> **给执行代理的说明**：本计划按任务逐条执行，每完成一个任务勾选 checkbox 并本地提交；任务之间通过各任务的「接口」段衔接，不要自行改签名或命名。执行前先读需求文档与下方全局约束。
> **文档状态**：v1.0（基于 PRD v1.4 编写，待评审）
> **需求规格**：[智能容量指挥官需求prd.md](./智能容量指挥官需求prd.md)（v1.4）
> **上级依据**：集合根 [AGENTS.md](../../../AGENTS.md)、本工程 [AGENTS.md](../../AGENTS.md)、[ARCHITECTURE.md](../../ARCHITECTURE.md)
> **前置已完成**：三工程脚手架（含登录鉴权、SSE 透传、Electron 壳、双 SQLite 迁移器）与 `app-agent-core` 基础能力（会话/流式/取消/审批/恢复）。

**目标**：在已完成的 `app-caption` 脚手架与 `app-agent-core` 之上，交付 PRD v1.4 定义的完整智能容量指挥官（Web 端 `java-caption-server` + `web-caption-vue`，以及桌面端 `app-caption-client` 业务落地）：多系统纳管与配置化指标、离线文件落盘与版本管理、经智能体完成的分析/基线/对比/推演、容量台账与预警待办。

**架构**：后端按业务域拆 `modules`（dictionary / system / ops / analysis / baseline / forecast / alert / cockpit），所有分析类动作经统一的 `AgentRunExecutor` 组装 Prompt 并调用 `app-agent-core` 的 HTTP+SSE 接口，后台只做鉴权、持久化、归档与确定性校验；文件统一落盘 `caption.file.root`（默认 `D:\data\caption`），库中只存相对路径；前端为独立 Vue 3 单页应用，以「简洁优先」的信息层级呈现四大模块。

**技术栈**：Java 21 / Spring Boot 3 / MyBatis Plus / Flyway（MySQL 8.4）/ WebClient SSE；Vue 3 + TypeScript + Vite + Element Plus + Pinia + Vue Router + ECharts + Vitest；Electron + better-sqlite3（客户端）。

---

## 全局约束（Global Constraints）

- **语言**：界面文案、代码注释、提交说明、文档一律简体中文（专有名词与代码标识符除外）。
- **时间与布尔**：MySQL 时间字段 `BIGINT` UTC 毫秒；布尔 `TINYINT(1)`；SQLite `INTEGER`。接口一律返回毫秒时间戳，前端按本地时区格式化展示。
- **双库隔离**：业务数据只写 `caption_db`；`agent_core_db` 由 core 独占，仅通过 `session_id/run_id/user_id` 逻辑关联，禁止跨库外键。
- **迁移规范**：已执行脚本不可修改；新增 `V2..V5` 版本连续；每次迁移同步更新 `java-caption-server/src/test/resources/schema-test.sql`（H2 MySQL 模式）。
- **文件主目录**：默认 `D:\data\caption`，配置 `caption.file.root` / 环境变量 `CAPTION_FILE_ROOT`；上传原件、派生文本、导出报告、切片、备份全部挂其下；库中只存相对路径；所有路径 resolve 后必须 `is_relative_to(root)`。
- **文件格式白名单**：文本 `txt/log/md/csv/json/xml/yaml/yml/ini/conf/html`；二进制解析 `pdf/docx/xlsx`（P1，由 core 解析工具产出派生文本文件）；单文件上限默认 50MB（`caption.file.max-size-bytes`）。
- **分析归属**：分析/基线/对比/推演/沙箱一律经 `app-agent-core` 执行（HTTP+SSE 7 类事件：`thinking/tool_call/tool_result/approval/message/error/done`）；后台 Java 不直接调模型做推理；SSE 全链路关闭缓冲与压缩。
- **结构化输出**：严格按 PRD 4.3 的 JSON 字段；`missing` 指标 `extractedValue="未在文本中检出"`、`saturationPct=-1`；解析失败修复重试 ≤2 次，仍失败进 `error`，不产生残缺归档。
- **密钥**：模型 API Key 仅服务端 AES-256-GCM 加密存库（主密钥环境变量 `CAPTION_SECRET_KEY`，Base64 32 字节），接口只返回 `hasApiKey`，严禁下发前端或写日志。
- **权限**：登录由后端负责（未登录 401）；角色 `OPS_ENGINEER / ARCHITECT / LEAD / ADMIN` 越权 403；数据按 `tenant_id` 隔离，跨租户访问返回 404；`created_by` 记录归属。
- **界面简洁**：遵循 PRD 6.1 总则与 UI-01～UI-08：一屏一主任务、主操作唯一、渐进披露、卡片 ≤3 关键指标 + 一句话结论、表单必填 ≤6、加载用骨架屏、无装饰性元素。
- **去 Mock**：正式页面禁止静态假数据；所有列表/报告在生命周期钩子调真实接口并配加载/空态/错误重试。
- **部署**：`D:\app\<app>\` 每应用一子目录，数据根 `D:\data\caption` 与程序目录分离；core 仅监听 `127.0.0.1`；构建产物 `bin/<对象>/<环境>/`。
- **测试门禁**：后端 `mvn -q test` 全绿；前端 `pnpm test`、`pnpm typecheck`、`pnpm build` 通过；每任务完成即本地 commit（`feat(caption): ...`），不推送。
- **技能路由**：前端页面实现必须且仅使用 `ui-ux-pro-max` 技能；修改完成后按 `verification-before-completion` 验证。

## 评审关注点（Review Focus）

1. **路径穿越与逃逸**：`file_name` 含 `..`、`/`、`\`、NUL 或指向主目录之外的绝对路径时，上传/编辑/读取都必须拒绝且不落盘（Task 7 测试覆盖）。
2. **模型输出不合规**：返回 Markdown 包裹 JSON、缺字段、`saturationPct` 越界、`missing` 却给出数值——必须走校验/修复/降级，绝不写入残缺报告（Task 12 测试覆盖）。
3. **并发与中断**：同一文件 `analyzing` 期间重复发起分析返回 409；断线后 `resume` 补发事件不丢终态；取消后文件回 `pending` 且无归档（Task 12/15 测试覆盖）。
4. **跨租户/越权**：携带其他租户的 systemId / reportId / fileId 访问必须 404；低权限角色调配置中心/推演接口必须 403（Task 2 测试覆盖）。
5. **基线唯一与陈旧输入**：同一系统同一时期并发设置两份基线只允许一份生效；推演使用缺失或超期基线时置信度强制降为 `low` 并记录原因（Task 16/19 测试覆盖）。

---

## 一、总体路线与里程碑

| 里程碑 | 范围 | 任务 | 退出条件 |
| --- | --- | --- | --- |
| M1 配置与接入 | 迁移、权限、配置中心、系统接入、文件存储与投喂、前端壳与配置页 | Task 1–11 | 配置/系统/批次/文件全链路真实接口可用，文件落盘可追溯 |
| M2 单文件体检与归档 | 分析编排、报告归档、容量台账、趋势、重分析对比、前端体检交互 | Task 12–15 | SINGLE_FILE 全链路可用，失败可重试，台账可查 |
| M3 基线与对比 | 时期基线合并、设基线、跨时期对比与前端页面 | Task 16–18 | 基线唯一，退化信号表与对比报告可归档 |
| M4 推演、预案与预警 | 容量推演、三情景/置信度、倒计时回写、预警规则与待办、推演页 | Task 19–21 | 推演可归档，倒计时联动生效，预警可触发 |
| M5 指挥舱与交付 | 指挥舱聚合、全局检索、端到端验证、部署脚本 | Task 22–24 | 四大模块可用，构建/测试门禁通过 |
| Part B 桌面客户端 | 本地 SQLite 业务迁移、IPC、分析链路、远端切换、打包 | Task 25–26 | 客户端本地链路冒烟通过 |

依赖顺序：Task 1 → 2 → 3..8 → 9..11 → 12 → 13..15 → 16 → 17 → 19 → 20 → 22 → 23 → 24 → 25 → 26。前端 Task 9 只依赖 Task 2 的登录角色契约即可先行开发，不阻塞后端。

### 1.1 跨工程依赖（`app-agent-core` 最小扩展）

当前 core 契约：`POST /api/v1/sessions`、`POST /api/v1/runs/stream {session_id, input}`、`cancel`、`approval`、`resume`；server 工具仅 `read_workspace_file`（按 `MAX_TOOL_OUTPUT_CHARS` 截断，默认 8000）与 `http_tool_placeholder`。以下扩展在 `app-agent-core` 侧另行排期，app-caption 通过 `CoreAgentClient` 适配，缺省时按「降级行为」执行，不阻塞主链路：

| 编号 | core 扩展 | 用途 | 缺省降级行为 |
| --- | --- | --- | --- |
| D1 | `RunStreamRequest` 增加可选 `model_overrides`（stage→model）与 `metadata` | CF-24 环节级路由、CF-25 降级链 | 使用 core 默认模型；界面标注「由 core 默认引擎执行」 |
| D2 | `done` 事件 payload 增加 `usage {prompt_tokens, completion_tokens, model}` | CF-26 Token 统计、CF-27 预算 | 用量记 0 并标 `usage_available=false`，不展示假成本 |
| D3 | 文件读取/语义切片工具（取消 8000 截断或提供 `slice_document` 工具），输出 `chunk_meta`；文档解析工具支持 pdf/docx/xlsx | SY-22 超长文本切片、SY-1D 文档解析 | 由 Prompt 约定模型输出 `chunkMeta`；超长文件提示可能截断；PDF 解析返回 501 |
| D4 | 模型连通性测试端点（可选） | CF-22 Ping | 后台 `ModelPingService` 发 1 token 连通性请求（仅测试，不做分析推理） |

---

## 二、目标代码结构与模块职责

### 2.1 后端新增包（`com.caption.server.modules.*`）

```text
modules/
├── common/            # 已有 api/exception/time；新增 common/security（Role、@RequireRole、PermissionInterceptor）、common/tenant（TenantGuard）
├── auth/              # 已有；扩展 role 字段、登录与 /me 返回 role
├── config/            # 已有；新增 CaptionFileProperties、CaptionSecretCipher
├── dictionary/        # 指标、时期、文件类目、Skill（定义+版本）、模型路由、环节路由、系统设置、Token 用量
├── system/            # 纳管系统与系统指标绑定
├── ops/               # 维护批次、运维文件、文件版本；storage/FileStorageService
├── analysis/          # 报告、指标行、容量台账；client/CoreAgentClient、prompt/PromptAssembler、parse/AnalysisResultParser、service/AgentRunExecutor
├── baseline/          # period_baseline 与基线唯一性维护
├── forecast/          # 跨时期对比、容量推演、倒计时、预警规则、风险待办、调度器
├── cockpit/           # 指挥舱聚合、全局检索、审计流
└── audit/             # 已有 AuditService
```

### 2.2 前端目录（`web-caption-vue/src`）

```text
api/        auth.ts agent.ts system.ts ops.ts analysis.ts forecast.ts config.ts cockpit.ts
types/      agent.ts capacity.ts config.ts forecast.ts cockpit.ts
stores/     auth.ts agent.ts system.ts config.ts
layouts/    MainLayout.vue（左导航 + 顶栏：面包屑/全局检索/主题切换/接入系统）
views/      LoginView.vue CockpitView.vue SystemsView.vue ForecastView.vue ConfigView.vue WorkspaceView.vue（保留为智能体调试）
components/
  common/   PageHeader.vue StatusTag.vue SkeletonBlock.vue EmptyState.vue MetricCard.vue EvidenceDrawer.vue BaseChart.vue
  cockpit/  SystemHealthCard.vue CountdownPanel.vue RiskTodoPanel.vue ActivityFeed.vue
  system/   SystemEditorDrawer.vue BatchPanel.vue FileUploadDialog.vue FileEditorDrawer.vue ReportDrawer.vue MetricTrendPanel.vue ReportDiffDrawer.vue
  forecast/ ComparePanel.vue ForecastForm.vue ForecastResultTabs.vue KneeCurveChart.vue ScenarioTable.vue CountdownDrawer.vue AlertRulePanel.vue
  config/   MetricDictionaryPanel.vue PeriodCategoryPanel.vue SkillPanel.vue SkillSandboxDrawer.vue ModelRoutingPanel.vue TokenUsagePanel.vue
utils/      format.ts（时间/数字/饱和度格式化）
styles/     theme.css（CSS 变量：深色 #0B0F19 / 浅色 #F4F6F9、状态色）
```

### 2.3 文件存储目录（相对 `caption.file.root`）

```text
<root>/
├── uploads/<tenant_id>/<system_code>/<batch_id>/<file_id>_v<version>_<safe_name>   # 上传/粘贴原件
├── uploads/<tenant_id>/<system_code>/<batch_id>/derived/<file_id>_v<version>.txt   # pdf/docx/xlsx 派生文本
├── reports/<tenant_id>/<system_code>/<report_id>.md                                 # 导出报告
├── chunks/<run_id>/                                                                  # 切片中间产物（可清理）
└── backups/                                                                          # 清理前备份
```

### 2.4 核心流程

**单文件分析时序**：

```text
前端 POST /api/analysis/files/{fileId}/run (Accept: text/event-stream)
  → AnalysisController → AnalysisOrchestrator.runSingleFile(fileId, user, sink)
    1. CAS 更新 ops_file：status IN (pending,error) → analyzing（失败 409）
    2. 载入 system / period / category / skill(current revision) / metrics
    3. SkillTemplateRenderer.render + PromptAssembler.build(SINGLE_FILE) → input
    4. CoreAgentClient.createSession + runStream(input) → SSE 事件流
    5. 逐事件转发前端（信封字段原样）；首事件捕获 run_id/session_id 落 ops_file
    6. 汇总最终 message JSON → AnalysisResultParser 校验（失败携带错误重试 ≤2）
    7. @Transactional archive：analysis_report + report_metric_row + capacity_ledger_entry
       + ops_file(status=archived, analysis_id) + managed_system 快照 + audit
    8. 转发 done（payload 带 reportId）；任何失败 → ops_file(error) + error 事件
断线恢复：GET /api/analysis/files/{fileId}/status 得 runId → 前端调 /api/agent/runs/{runId}/resume?after_seq_no=
取消：POST /api/analysis/runs/{runId}/cancel → core cancel → ops_file 回 pending（无归档）
```

**文件状态机**：`pending → analyzing → archived`；`analyzing → error`（可重试，重试走 `error → analyzing`）；`archived` 文件编辑后 `version+1` 仍为 `archived`（旧报告保留并标记「源文件已更新」，显式重新分析生成新报告）。

---

## 三、关键设计决策

### 3.1 数据库迁移规划（caption_db，MySQL 8.4）

| 版本 | 脚本 | 内容 |
| --- | --- | --- |
| V2 | `V2__init_config_and_system.sql` | `sys_user` 加 `role`；`metric_definition`、`business_period`、`file_category`、`skill_definition`、`skill_revision`、`model_routing`、`model_stage_binding`、`caption_setting`、`managed_system`、`system_metric_binding` + 预置数据 |
| V3 | `V3__init_ops_file.sql` | `ops_batch`、`ops_file`、`ops_file_version` |
| V4 | `V4__init_analysis_ledger.sql` | `analysis_report`、`report_metric_row`、`capacity_ledger_entry`、`period_baseline` |
| V5 | `V5__init_forecast_alert.sql` | `forecast_run`、`compare_run`、`special_event_countdown`、`alert_rule`、`alert_todo`、`token_usage_record` |

关键字段（全部含 `create_time`/`update_time`，租户字段 `tenant_id VARCHAR(64)`，布尔 `TINYINT(1)`）：

- `metric_definition(id, tenant_id, code, name, dimension, unit, warn_threshold, crit_threshold, weight, is_mandatory, prompt_hint, sort_order, enabled)`；唯一 `(tenant_id, code)`。
- `business_period(id, tenant_id, code, name, importance, default_multiplier DECIMAL(6,2), sort_order, enabled)`；唯一 `(tenant_id, code)`。
- `file_category(id, tenant_id, code, name, bound_skill_id, description, sort_order, enabled)`；唯一 `(tenant_id, code)`。
- `skill_definition(id, tenant_id, code, name, description, role, template MEDIUMTEXT, current_version, is_builtin, enabled)`；唯一 `(tenant_id, code)`。
- `skill_revision(id, skill_id, version, role, template MEDIUMTEXT, note, created_by, create_time)`；唯一 `(skill_id, version)`。
- `model_routing(id, tenant_id, name, provider_label, model_name, base_url, api_key_cipher VARCHAR(1024), token_limit, chunk_strategy, is_primary, enabled, description, price_input_per_1k DECIMAL(12,6), price_output_per_1k DECIMAL(12,6), sort_order)`。
- `model_stage_binding(id, tenant_id, stage VARCHAR(32), model_id, fallback_model_id NULL, retry_count INT DEFAULT 1, timeout_sec INT DEFAULT 120)`；唯一 `(tenant_id, stage)`；`stage ∈ PREFILTER|CHUNK_SUMMARY|METRIC_EXTRACT|REASONING|REPORT`。
- `caption_setting(id, tenant_id, setting_key, setting_value VARCHAR(2048))`；唯一 `(tenant_id, setting_key)`；键：`forecast.scenario_float_pct=20`、`forecast.baseline_stale_days=30`、`model.single_run_token_budget=0`、`model.monthly_budget_tokens=0`。
- `managed_system(id, tenant_id, name, code, business_line, tier, owner, architecture, health_score INT DEFAULT 0, status VARCHAR(16) DEFAULT 'healthy', bottleneck_summary VARCHAR(1024), last_analyzed_at BIGINT NULL, created_by)`；唯一 `(tenant_id, code)`。
- `system_metric_binding(id, system_id, metric_id, tenant_id)`；唯一 `(system_id, metric_id)`。
- `ops_batch(id, tenant_id, system_id, title, period_id, capture_window, operator_name, remark, created_by)`。
- `ops_file(id, tenant_id, system_id, batch_id, file_name, safe_name, category_id, period_id, capture_window, remark, storage_path, size_bytes, checksum_sha256 CHAR(64), content_type, version INT DEFAULT 1, status VARCHAR(16), error_msg, analysis_id BIGINT NULL, current_run_id VARCHAR(64), current_session_id VARCHAR(64), source_type VARCHAR(16) DEFAULT 'upload', source_file_id BIGINT NULL, deleted TINYINT(1) DEFAULT 0, uploaded_by, uploaded_at BIGINT)`；索引 `(batch_id)`、`(system_id)`、`(tenant_id, status)`。
- `ops_file_version(id, file_id, version, storage_path, size_bytes, checksum_sha256, note, created_by, create_time)`；唯一 `(file_id, version)`。
- `analysis_report(id, tenant_id, system_id, batch_id NULL, file_id NULL, period_id, category_id VARCHAR(64), analysis_mode VARCHAR(32), title, is_baseline TINYINT(1) DEFAULT 0, health_score INT NULL, status VARCHAR(16) NULL, headline_summary VARCHAR(1024), top_bottlenecks TEXT, markdown_report MEDIUMTEXT, chunk_meta TEXT, result_json MEDIUMTEXT NULL, confidence VARCHAR(8) NULL, assumptions TEXT, file_version INT NULL, session_id, run_id, created_by)`；索引 `(tenant_id, system_id, period_id)`、`(file_id)`、`(analysis_mode)`。
- `report_metric_row(id, report_id, code, name, unit, extracted_value, threshold_rule, saturation_pct DECIMAL(6,2), status, evidence_note, sort_order)`。
- `capacity_ledger_entry(id, tenant_id, system_id, period_id, metric_code, metric_name, unit, numeric_value DECIMAL(18,4) NULL, raw_value VARCHAR(255), saturation_pct DECIMAL(6,2), status, report_id, file_id NULL, batch_id NULL, evidence_note, recorded_at BIGINT)`；索引 `(tenant_id, system_id, metric_code, recorded_at)`。
- `period_baseline(id, tenant_id, system_id, period_id, report_id, period_name, peak_tps, cpu_pct, mem_pct, db_active_sessions, pool_used_pct, avg_rt_ms, health_score, status, key_note VARCHAR(1024), is_current TINYINT(1) DEFAULT 1)`；索引 `(tenant_id, system_id, period_id, is_current)`；唯一性由服务层事务保证（设新基线时同系统同时期旧基线 `is_current=0`、旧报告 `is_baseline=0`）。
- `forecast_run(id, tenant_id, system_id, report_id, baseline_period_id, countdown_id NULL, event_name, growth_mode VARCHAR(32), growth_value DECIMAL(12,4), target_tps DECIMAL(18,2) NULL, target_concurrency INT NULL, architecture_change VARCHAR(1024), scenario_float_pct DECIMAL(6,2), result_json MEDIUMTEXT, confidence VARCHAR(8), confidence_reason VARCHAR(512), assumptions TEXT, status VARCHAR(16), session_id, run_id, created_by)`。
- `compare_run(id, tenant_id, system_id, report_id, period_ids TEXT, result_json MEDIUMTEXT, markdown_report MEDIUMTEXT, status VARCHAR(16), session_id, run_id, created_by)`。
- `special_event_countdown(id, tenant_id, system_id, event_name, target_date BIGINT, target_multiplier DECIMAL(6,2), predicted_saturation_pct DECIMAL(6,2) NULL, status VARCHAR(16) NULL, has_playbook TINYINT(1) DEFAULT 0, last_evaluated_at BIGINT NULL, created_by)`。
- `alert_rule(id, tenant_id, name, day_threshold INT, saturation_threshold DECIMAL(6,2), require_missing_playbook TINYINT(1) DEFAULT 1, enabled TINYINT(1) DEFAULT 1, sort_order)`。
- `alert_todo(id, tenant_id, rule_id, countdown_id, system_id, lead_day_bucket INT, saturation_pct DECIMAL(6,2), message VARCHAR(512), status VARCHAR(16) DEFAULT 'open', triggered_at BIGINT, closed_by BIGINT NULL, closed_at BIGINT NULL)`；唯一 `(countdown_id, rule_id)` 防重复提醒。
- `token_usage_record(id, tenant_id, system_id NULL, report_id NULL, session_id, run_id, stage VARCHAR(32), model_name VARCHAR(128), prompt_tokens INT, completion_tokens INT, total_tokens INT, cost_amount DECIMAL(14,6), recorded_at BIGINT, usage_available TINYINT(1) DEFAULT 1)`。

### 3.2 预置数据（V2 种子，`tenant_id=''` 作为全局默认；查询时当前租户优先、缺省回退全局默认）

- **23 项指标**：取原型 `INITIAL_METRICS` 的 23 个 code（12 项核心 + 11 项行业模板）。**决策**：按 PRD CF-01 全部置 `is_mandatory=1`；若评审确认保留原型「12 必选 + 11 可选模板」语义，仅改 V2 INSERT 的 `is_mandatory` 值，不动表结构。
- **6 个业务时期**：`DAILY_BASE(1.0)`、`MONTH_END(1.8)`、`YEAR_END(2.3)`、`SPRING_FEST(2.6)`、`PROMO_1111(2.8)`、`POST_RELEASE(1.2)`。
- **6 个文件类目**：`HOST_OS`、`DB_AWR`、`MW_JVM`、`LOAD_TEST`、`BIZ_TPS`、`INCIDENT_PM`，默认绑定 `SKILL_SINGLE_FILE_ANALYSIS`。
- **5 个 Skill**：`SKILL_SINGLE_FILE_ANALYSIS`、`SKILL_PERIOD_BASELINE_BUILD`、`SKILL_MULTI_PERIOD_COMPARE`、`SKILL_CAPACITY_FORECAST`、`SKILL_EMERGENCY_PLAN`，模板取原型 `INITIAL_SKILLS` 首个版本，各自生成 `skill_revision v1.0`。
- **不预置**模型路由、系统、批次、文件、报告、倒计时（正式环境无静态假数据）；模型由管理员在配置中心配置。

### 3.3 Skill 模板变量与渲染规则

- 支持变量：`{{role}}`、`{{system_name}}`、`{{system_tier}}`、`{{architecture_context}}`、`{{mandatory_metrics}}`、`{{custom_metrics}}`、`{{period_tag}}`、`{{file_category}}`。
- `SkillTemplateRenderer.render(String template, Map<String,String> vars): String`：精确替换 `{{key}}`，未知变量保留原样并 warn；指标变量由指标定义拼成多行：`- [code] 名称（维度/单位）预警: warn；高危: crit；提示: promptHint`。
- 模板渲染后由 `PromptAssembler` 追加：输出 JSON Schema 说明、`missing` 规则、证据要求、仅可读取给定相对路径的约束（禁止编造）。

### 3.4 分析契约（模式、Schema、解析与修复）

| 模式 | 输入附加 | 输出 JSON 顶层字段 |
| --- | --- | --- |
| `SINGLE_FILE` | fileId、相对路径 `storage_path`、类目/时期/指标 | `healthScore, status, headlineSummary, topBottlenecks[], extractedMetrics[], markdownReport` |
| `PERIOD_BASELINE` | 同系统同时期已归档报告摘要列表 | 同上 + `baselineMetrics {peakTps,cpuPct,memPct,dbActiveSessions,poolUsedPct,avgRtMs}` |
| `MULTI_PERIOD_COMPARE` | 多时期基线摘要 | `scalingEfficiencyNote, degradationSignals[{component,tpsGrowthFactor,resourceGrowthFactor,diagnosis,severity}], markdownReport` |
| `CAPACITY_FORECAST` | 基准基线、事项、增长模式/目标 TPS/并发、架构变更、浮动比例 | `predictedOverallScore, predictedStatus, firstBottleneck{...}, forecastMetrics[], kneeCurvePoints[], playbook{...}, scenarios[], assumptions[], confidence` |
| `SANDBOX_RAW` | 测试文本 + 编译后 Prompt | 任意模型原始输出（不归档） |

- `AnalysisResultParser.parse(AnalysisMode mode, String rawText): JsonNode`：去除 `json` 代码围栏 → 截取首个 `{` 到最后一个 `}` → Jackson 解析 → 按模式校验必填字段/类型/枚举/范围（`healthScore 0..100`、`status ∈ healthy|warning|critical`、`topBottlenecks ≤3`、`saturationPct == -1` 当且仅当 `status == missing`、`missing` 的 `extractedValue` 必须为 `未在文本中检出`）。失败抛 `AnalysisResultInvalidException(List<String> errors)`。
- 修复重试：捕获后在同一 session 追加输入：`上一次输出不满足约束：<errors>。请只返回修正后的完整 JSON，不要输出其它内容。` 最多 2 次；仍失败 → `ops_file.status=error`，`error_msg` 记录原因，发 `error` 事件（`code=ANALYSIS_OUTPUT_INVALID, retryable=true`）。
- 确定性校验（PRD 4.6）：`saturationPct` 若与 `extractedValue`/阈值明显矛盾（如 >100 或 <0 且非 -1）→ 追加 `[需人工复核]` 到 `evidenceNote`，不静默采纳；`numericValue` 解析失败置 NULL。
- 归档时 `analysis_report.result_json` 保存完整 JSON（推演/对比），`extracted_metrics` 拆入 `report_metric_row`；`capacity_ledger_entry` 仅写入 `status != missing` 的行（`numeric_value` 可空，保留 `raw_value`）。
- 基线/对比/推演复用同一 `AgentRunExecutor`，区别仅在 `AnalysisTaskSpec`（mode + 上下文 + 归档处理器）。`CoreAgentClient` 将 SSE 解析为 `AgentEvent(eventType, payload, seqNo, runId, sessionId, timestamp)`，`done` 时汇总最终 `message` 文本。

### 3.5 模型路由、密钥与 Ping

- `CaptionSecretCipher`：AES-256-GCM，主密钥环境变量 `CAPTION_SECRET_KEY`（Base64 32 字节）；密文 `base64(iv(12)+ciphertext+tag(16))`；未配置主密钥时保存密钥返回 500 `SECRET_KEY_MISSING`。
- 模型路由响应永不返回 `apiKey`/`apiKeyCipher`，仅 `hasApiKey: boolean`；更新时 `apiKey` 为空表示保留原密钥，显式 `clearApiKey: true` 清空。
- 主引擎唯一：设置 `isPrimary=true` 时事务内将同租户其它路由置 0；当前无主引擎时拒绝 `isPrimary=false`（CF-21）。
- 环节路由：`model_stage_binding` 未配置的 stage 继承主引擎；`fallbackModelId` 未配置时按 `isPrimary` 顺序取下一个可用引擎；全链失败返回明确错误（CF-25）。
- `ModelPingService.ping(modelId)`：WebClient 向 `{baseUrl}/chat/completions` 发 `max_tokens=1`、`messages=[{"role":"user","content":"ping"}]`，超时 10s，返回 `{ok, latencyMs, modelName, message}`；失败返回 `ok=false` + 明确原因（401/超时/网络），不记录 Key。仅连通性测试，不做业务推理。
- Token 用量：分析完成后从 core `done.payload.usage` 读取写 `token_usage_record`；无 `usage` 时写 `usage_available=0`、tokens=0；成本 = `prompt_tokens/1000*price_input + completion_tokens/1000*price_output`；`GET /api/config/token-usage?from=&to=&systemId=` 返回按系统/时期/引擎汇总。
- 预算（CF-27，P2）：发起前检查 `model.single_run_token_budget` 与当月 `model.monthly_budget_tokens`，超限返回 409 `BUDGET_EXCEEDED`；月度达到 80% 时在 `caption_setting` 记提醒标记并由指挥舱待办展示（不做外部通知）。

### 3.6 权限矩阵（AU-02/AU-03）

| 接口组 | OPS_ENGINEER | ARCHITECT | LEAD | ADMIN |
| --- | --- | --- | --- | --- |
| 指挥舱/报告/台账/检索/审计流（读） | ✓ | ✓ | ✓ | ✓ |
| 系统接入与编辑 | ✓ | ✓ | – | ✓ |
| 批次/文件投喂/编辑/删除/分析/重试/取消/设基线 | ✓ | – | – | ✓ |
| 对比/推演/预案/倒计时维护 | – | ✓ | – | ✓ |
| 配置中心（指标/时期/类目/Skill/模型/预警规则/设置） | – | – | – | ✓ |
| 审计明细查看 | – | – | ✓ | ✓ |

实现：`@RequireRole({Role.ADMIN})` 标注 Controller 方法，`PermissionInterceptor` 在 `AuthInterceptor` 之后执行（读取 `UserContext.require().role()`），不满足抛 `BizException.forbidden` → 403；未登录仍 401。所有业务查询强制 `.eq(tenantId, user.tenantId())`；按 id 查询后校验租户，不匹配按 404 处理（不泄露存在性）。`created_by` 记录创建人。

### 3.7 预警规则与倒计时

- `special_event_countdown.target_date` 为 UTC 毫秒；`daysRemaining = max(0, ceil((targetDate - now) / 86_400_000))`。
- 每日调度 `@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Shanghai")` 调 `AlertEvaluationService.evaluateAll()`；另提供 `POST /api/forecast/evaluate-alerts`（ARCHITECT/ADMIN）手动触发。
- 命中条件：`rule.enabled && daysRemaining <= rule.dayThreshold && countdown.predictedSaturationPct >= rule.saturationThreshold && (!rule.requireMissingPlaybook || !countdown.hasPlaybook)`；命中插入 `alert_todo`（唯一键 `(countdown_id, rule_id)` 冲突则跳过），写审计 `alert_trigger`。
- 待办关闭：`POST /api/forecast/todos/{id}/close` → `status=closed, closed_by, closed_at`。
- 回测校准（FC-22，P2）：新基线设为当前时，查同系统最近一次已归档 `CAPACITY_FORECAST`，计算 `predictedOverallScore - health_score` 偏差写入审计明细（不新增表）。

### 3.8 前端信息架构与简洁性落地

- 路由：`/login`、`/cockpit`、`/systems`、`/systems/:systemId`、`/forecast`、`/config`（`?tab=metrics|skills|models`）、`/workspace`（保留）。
- 布局：左侧导航 4 项（指挥舱/纳管系统中心/智能预测与预案推演/配置中心），顶栏面包屑 + 全局检索（防抖 300ms）+ 主题切换 + 「接入系统」主按钮。
- 简洁性硬约束（UI-01～08）：每页 `PageHeader` 仅一个 primary 按钮；`MetricCard` 最多 3 个指标 + 一句话结论；长文本/证据/切片元数据进 `EvidenceDrawer` 或折叠面板；表单必填 ≤6、高级项放 `el-collapse`；加载用 `SkeletonBlock`（不用全屏遮罩）；错误用 `ElMessage` + 可重试按钮；状态统一 `StatusTag`（healthy/warning/critical/missing）；配置中心用 `el-tabs` 三页签；窄屏表格转卡片；文案统一术语。
- 主题：`theme.css` 定义 `--bg/--surface/--text/--border/--healthy/--warning/--critical`，`html[data-theme=dark|light]`，默认 dark，切换写 `localStorage.caption_theme`。
- 图表：`BaseChart.vue` 封装 ECharts（按需引入 Line/Bar/Gauge + Grid/Tooltip/Legend），趋势图与拐点曲线共用。
- 权限：`useAuthStore` 保存 `role`；路由 `meta.roles` 守卫；无权限菜单隐藏 + 接口 403 提示。

### 3.9 测试策略与门禁

- 后端：沿用 `application-test.yml`（H2 MySQL 模式、Flyway 关闭）+ `schema-test.sql` 同步全部新表；Controller 用 `@SpringBootTest` + `MockMvc`，core 用 `MockWebServer` 模拟 SSE；每个迁移补 `FlywayMigrationTest` 断言（脚本存在、版本连续、关键表/列）。门禁 `mvn -q test`。
- 前端：新增 `vitest` + `@vue/test-utils` + `jsdom`（`pnpm test`）；对 `utils/format.ts`、`api/http.ts`、`stores/*` 及关键组件（`StatusTag`/`MetricCard`/`ForecastResultTabs`）写单测；门禁 `pnpm test`、`pnpm typecheck`、`pnpm build`。
- 客户端：`pnpm test`、`pnpm typecheck`、`pnpm build`；SQLite 迁移用内存库单测。
- 每个 Task 完成后本地 commit；禁止提交 `.env`、密钥与真实数据。

---

## 四、分步实施任务

> 通用约定：每个 Task 开始前先写（或补）失败测试，再实现到测试通过，最后跑该任务的门禁命令并本地 commit。后端测试命令均为在 `java-caption-server` 下执行 `mvn -q -Dtest=<TestClass> test`；前端命令均在 `web-caption-vue` 下执行。

### 阶段一 M1：配置与接入

### Task 1：V2 迁移（配置字典、系统、设置）与预置数据

**覆盖需求**：CF-01、CF-02、CF-03、CF-04、CF-10、CF-20、CF-21、AU-02（role 列）
**文件**：
- Create: `java-caption-server/src/main/resources/db/migration/mysql/V2__init_config_and_system.sql`
- Modify: `java-caption-server/src/test/resources/schema-test.sql`、`java-caption-server/src/test/java/com/caption/server/FlywayMigrationTest.java`

**接口**：
- 产出 3.1 中 V2 的全部表与索引；种子：23 条 `metric_definition`（`tenant_id=''`，全部 `is_mandatory=1`）、6 条 `business_period`、6 条 `file_category`（绑定 `SKILL_SINGLE_FILE_ANALYSIS`）、5 条 `skill_definition` + 各 1 条 `skill_revision(v1.0)`、4 条 `caption_setting` 默认值；`sys_user` 增加 `role VARCHAR(32) NOT NULL DEFAULT 'OPS_ENGINEER'`。
- 种子 `metric_definition` 的 23 个 code 必须与原型一致：`OS_CPU_PEAK, OS_LOAD_RATIO, OS_MEM_USED, OS_SWAP_USED, IO_DISK_USED, IO_DISK_IOPS, IO_DISK_AWAIT, NET_NIC_UTIL, NET_TCP_TIMEWAIT, BIZ_TPS_PEAK, BIZ_RT_AVG, BIZ_SUCC_RATE, DB_ACTIVE_SESSIONS, DB_LOCK_WAITS, DB_REDO_SYNC_MS, DB_POOL_ACTIVE, GW_CONCURRENT_CONN, NGX_ACCEPT_QUEUE, REDIS_HIT_RATE, JVM_STW_MAX, JVM_OLD_GEN_PCT, INS_BATCH_DURATION, MQ_CONSUMER_LAG`。

- [ ] **Step 1：写迁移断言（失败）**
  在 `FlywayMigrationTest` 增加用例 `v2MigrationContainsConfigTablesAndSeeds`：断言 `V2__init_config_and_system.sql` 存在、包含 `metric_definition/business_period/file_category/skill_definition/skill_revision/model_routing/caption_setting/managed_system/system_metric_binding` 建表语句与 `sys_user` 的 `role` 列；断言种子 INSERT 覆盖 23 个 metric code。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=FlywayMigrationTest test`
  Expected: FAIL（V2 脚本不存在）。
- [ ] **Step 3：编写 V2 SQL 与测试 schema**
  DDL 按 3.1 字段定义（时间 `BIGINT NOT NULL`、布尔 `TINYINT(1)`、`ENGINE=InnoDB DEFAULT CHARSET=utf8mb4`）；种子 INSERT 使用显式 `tenant_id=''`；`skill_revision` 的模板取原型 5 个 Skill 的首版文本。同步在 `schema-test.sql` 追加 H2 兼容建表语句（去掉 `ENGINE/CHARSET/COLLATE`、`MEDIUMTEXT` 改 `CLOB`、`AUTO_INCREMENT` 保留）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=FlywayMigrationTest test` → PASS；再 `mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git add ... && git commit -m "feat(caption): add V2 config and system migration with seed data"`

### Task 2：角色权限框架、登录返回角色与租户隔离

**覆盖需求**：AU-01、AU-02、AU-03
**文件**：
- Create: `java-caption-server/src/main/java/com/caption/server/common/security/{Role.java, RequireRole.java, PermissionInterceptor.java}`、`.../common/tenant/TenantGuard.java`
- Modify: `.../modules/auth/entity/SysUser.java`、`.../modules/auth/UserContext.java`、`.../modules/auth/service/{TokenService.java, AuthService.java}`、`.../modules/auth/controller/AuthController.java`、`.../config/SecurityConfig.java`、`.../common/api/ErrorCode.java`（补 `CONFLICT(40900)`、`TOO_MANY_REQUESTS(42900)`、`PAYLOAD_TOO_LARGE(41300)`、`UNSUPPORTED_MEDIA_TYPE(41500)`）
- Test: `.../modules/auth/AuthControllerTest.java`、新建 `.../common/security/PermissionInterceptorTest.java`

**接口**：
- `enum Role { OPS_ENGINEER, ARCHITECT, LEAD, ADMIN }`
- `@RequireRole({Role...})` 可标注 Controller 类或方法；`PermissionInterceptor` 在 `AuthInterceptor` 之后执行，未满足抛 `BizException.forbidden`（HTTP 403）。
- `UserContext.CurrentUser(long userId, String tenantId, String username, Role role)`；`UserContext.requireRole(Role... allowed)`。
- `TenantGuard.requireSameTenant(String tenantId, CurrentUser user)`：不一致抛 `BizException.notFound("资源不存在")`（HTTP 404）。
- 登录与 `/api/auth/me` 返回体增加 `role` 字段。

- [ ] **Step 1：写失败测试**
  覆盖：未带 Token 访问 `/api/systems` 返回 401；`OPS_ENGINEER` 访问标注 `@RequireRole(ADMIN)` 的测试端点返回 403；`ADMIN` 访问返回 200；`TenantGuard.requireSameTenant("t2", user(tenant="t1"))` 抛 404；登录响应与 `/me` 含 `role`。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=AuthControllerTest,PermissionInterceptorTest test` → FAIL。
- [ ] **Step 3：实现角色框架**
  扩展 `SysUser.role`、`TokenService` 签发/解析 `role` claim、`SecurityConfig` 注册两个拦截器（顺序：Auth → Permission）；`AuthService.login/currentUser` 返回 `role`；实现 `TenantGuard`。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=AuthControllerTest,PermissionInterceptorTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add role-based permission and tenant guard"`

### Task 3：配置中心字典 API（指标、业务时期、文件类目）

**覆盖需求**：CF-01、CF-02、CF-03、CF-04
**文件**：
- Create: `.../modules/dictionary/{entity,mapper,service,controller,dto}` 下 `MetricDefinition*`、`BusinessPeriod*`、`FileCategory*`
- Test: `.../modules/dictionary/DictionaryControllerTest.java`

**接口**：
- `GET/POST/PUT/DELETE /api/config/metrics`、`/api/config/periods`、`/api/config/categories`（写操作 `@RequireRole(ADMIN)`，读需登录）。
- 请求 DTO：`MetricRequest(code,name,dimension,unit,warnThreshold,critThreshold,weight,isMandatory,promptHint,sortOrder,enabled)`；`PeriodRequest(code,name,importance,defaultMultiplier,sortOrder,enabled)`；`CategoryRequest(code,name,boundSkillId,description,sortOrder,enabled)`。
- 规则：`code` 同租户唯一（重复 409）；必选指标（`isMandatory=1`）禁止删除（409 `MANDATORY_METRIC_IMMUTABLE`），允许改阈值/权重/提示；类目 `boundSkillId` 必须存在；查询返回「当前租户优先 + 全局默认（`tenant_id=''`）」。

- [ ] **Step 1：写失败测试**
  `DictionaryControllerTest`：ADMIN 创建定制指标 200 且列表可见；OPS 调 POST 返回 403；重复 code 返回 409；删除必选指标返回 409；修改必选指标阈值 200；类目绑定不存在的 Skill 返回 400。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=DictionaryControllerTest test` → FAIL（404）。
- [ ] **Step 3：实现实体/Mapper/Service/Controller**
  使用 MyBatis-Plus `BaseMapper` 与 `LambdaQueryWrapper`；所有查询带租户条件；返回统一 `Result<T>`；写操作调用 `AuditService.record`（action `config_update`）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=DictionaryControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add metric, period and category config APIs"`

### Task 4：Skill 管理 API 与模板渲染器

**覆盖需求**：CF-10、CF-11、CF-12、CF-13（后端渲染部分）
**文件**：
- Create: `.../modules/dictionary/skill/{entity/SkillDefinition.java, entity/SkillRevision.java, mapper/*, service/SkillService.java, service/SkillTemplateRenderer.java, controller/SkillController.java, dto/*}`
- Test: `.../modules/dictionary/SkillServiceTest.java`、`SkillTemplateRendererTest.java`

**接口**：
- `SkillTemplateRenderer.render(String template, Map<String,String> vars): String`。
- `GET /api/config/skills`；`GET /api/config/skills/{id}/revisions`；`POST /api/config/skills/{id}/publish` body `{role, template, note}` → 生成 `vN+1` 新 revision 并更新 `current_version`；`POST /api/config/skills/{id}/rollback` body `{version, note}` → 以旧版本内容生成新的 `vN+1` revision（历史不可篡改）；均 `@RequireRole(ADMIN)`。
- 沙箱接口在 Task 12 的 `AgentRunExecutor` 完成后接入：`POST /api/config/skills/{skillId}/sandbox`（SSE，不归档）。

- [ ] **Step 1：写失败测试**
  渲染器：已知变量全部替换；未知 `{{unknown}}` 原样保留；重复变量全部替换。Service：发布后 `current_version` 递增且新增 revision；回滚后 `current_version` 递增且模板等于旧版；发布后旧 revision 不变。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=SkillTemplateRendererTest,SkillServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  渲染用正则 `\{\{\s*([a-zA-Z0-9_]+)\s*\}\}` 替换；未知变量记录 warn 日志；Service 事务内写 `skill_revision` 与 `skill_definition`；版本号规则 `v<major>.<minor>` 取 `current_version` 递增 minor。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=SkillTemplateRendererTest,SkillServiceTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add skill versioning and template renderer"`

### Task 5：模型路由、密钥加密、Ping、环节路由与 Token 用量

**覆盖需求**：CF-20、CF-21、CF-22、CF-23、CF-24、CF-25、CF-26、CF-27
**文件**：
- Create: `.../config/CaptionSecretCipher.java`、`.../modules/dictionary/model/{entity/ModelRouting.java, entity/ModelStageBinding.java, entity/TokenUsageRecord.java, mapper/*, service/ModelRoutingService.java, service/ModelPingService.java, service/TokenUsageService.java, service/CaptionSettingService.java, controller/ModelConfigController.java, dto/*}`
- Test: `.../config/CaptionSecretCipherTest.java`、`.../modules/dictionary/ModelRoutingServiceTest.java`、`ModelPingServiceTest.java`

**接口**：
- `GET/POST/PUT/DELETE /api/config/models`（ADMIN）；视图对象只含 `hasApiKey`，永不返回密钥；`POST /api/config/models/{id}/ping` → `PingResult(ok, latencyMs, modelName, message)`。
- `GET/PUT /api/config/model-stages`（stage→{modelId, fallbackModelId, retryCount, timeoutSec}）；`GET/PUT /api/config/settings`（键值对）；`GET /api/config/token-usage?from=&to=&systemId=` → `{totalPromptTokens, totalCompletionTokens, totalCost, usageAvailable, items:[{systemId, modelName, totalTokens, cost}]}`。
- `CaptionSecretCipher.encrypt(String plain): String` / `decrypt(String cipher): String`；主密钥缺失抛 `SECRET_KEY_MISSING`。
- `ModelPingService.ping(ModelRouting model): PingResult`（WebClient，10s 超时，1 token）。

- [ ] **Step 1：写失败测试**
  Cipher：加解密回环一致、篡改密文抛异常、未配置主密钥报错。Service：创建带 key 后查询仅 `hasApiKey=true`；更新时 `apiKey` 为空保留旧密文、`clearApiKey=true` 清空；设 `isPrimary=true` 后其它路由 `is_primary=0`；无主引擎时设 `isPrimary=false` 拒绝；删除被 `model_stage_binding` 引用的模型 409。Ping：MockWebServer 200 → `ok=true` 且 `latencyMs>=0`；401 → `ok=false` 含原因；超时 → `ok=false`。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=CaptionSecretCipherTest,ModelRoutingServiceTest,ModelPingServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  Cipher 使用 `AES/GCM/NoPadding` + 12 字节随机 IV + 128 位 tag；Service 用 `@Transactional` 维护主引擎唯一；TokenUsageService 提供 `record(RunUsage)` 与聚合查询；Controller 加 `@RequireRole(ADMIN)`（用量查询对全部登录角色开放，仅返回本租户）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=CaptionSecretCipherTest,ModelRoutingServiceTest,ModelPingServiceTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add model routing, secret cipher, ping and token usage"`

### Task 6：纳管系统 API 与指标绑定

**覆盖需求**：SY-01、SY-02、SY-03、SY-04（后端）
**文件**：
- Create: `.../modules/system/{entity/ManagedSystem.java, entity/SystemMetricBinding.java, mapper/*, service/SystemService.java, controller/SystemController.java, dto/*}`
- Test: `.../modules/system/SystemControllerTest.java`

**接口**：
- `GET /api/systems`（可选 `keyword`，按健康分降序）；`POST /api/systems`、`PUT /api/systems/{id}`、`DELETE /api/systems/{id}`（存在文件或报告时 409）；写操作 `@RequireRole(OPS_ENGINEER, ARCHITECT, ADMIN)`。
- `PUT /api/systems/{id}/metrics` body `{customMetricIds: number[]}`：仅存非必选指标的绑定；必选指标不落 `system_metric_binding`，查询系统详情时自动合并返回（`isMandatory=1` 全量 + 已绑定制指标）。
- `GET /api/systems/{id}` 返回系统信息 + `metrics`（含 `mandatory` 标记）。

- [ ] **Step 1：写失败测试**
  创建系统 200；同租户重复 code 409；`PUT /metrics` 传入定制指标后详情返回 23 必选 + 定制指标；传入不存在的 metricId 400；删除有报告的系统 409；跨租户 GET 404。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=SystemControllerTest test` → FAIL。
- [ ] **Step 3：实现**
  Service 事务写 `managed_system` 与 `system_metric_binding`；系统详情合并必选指标（`is_mandatory=1` 且 `tenant_id IN (current,'')`，当前租户优先去重）；写审计。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=SystemControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add managed system and metric binding APIs"`

### Task 7：文件存储服务（可定制根目录、防穿越、校验、版本）

**覆盖需求**：SY-16、SY-17、SY-18、SY-19、SY-1B、SY-1C（落盘部分）
**文件**：
- Create: `.../config/CaptionFileProperties.java`（`@ConfigurationProperties("caption.file")`：`root=Path.of("D:\\data\\caption")`、`maxSizeBytes=52428800`、`allowedExtensions`）、`.../modules/ops/storage/{FileStorageService.java, FileValidationException.java, StoredFile.java}`
- Modify: `.../src/main/resources/application.yml`（`caption.file.root: \${CAPTION_FILE_ROOT:D:\\data\\caption}`、`max-size-bytes`、`allowed-extensions`）
- Test: `.../modules/ops/FileStorageServiceTest.java`

**接口**：
- `FileStorageService.store(long tenantId, String systemCode, long batchId, long fileId, int version, String originalName, byte[] content, String sourceType): StoredFile` → 返回 `{relativePath, safeName, sizeBytes, checksumSha256}`；`sourceType=DERIVED` 时落 `derived/` 子目录。
- `Path resolveSafe(String relativePath)`：拒绝空值、绝对路径、含 `..` 段、resolve 后不在 root 内的路径；`String readText(String relativePath, int maxChars)`；`void archiveAndRemove(String relativePath)`（删除前复制到 `backups/`）。
- `String safeName(String original)`：去除路径分隔符与控制字符，保留中文/字母/数字/._-，限长 120。

- [ ] **Step 1：写失败测试**
  含 `..\\evil.txt`、`../evil.txt`、`C:\\Windows\\x.txt`、`a/b.txt` 的原始名被清洗且落盘路径仍在 root 下；`resolveSafe("../x")`、`resolveSafe("C:/x")` 抛 `FileValidationException`；超过 `maxSizeBytes` 抛异常；扩展名不在白名单抛异常；同一文件两个版本路径不同且内容独立；checksum 等于 SHA-256 十六进制；`archiveAndRemove` 后原件不存在且 `backups/` 有副本。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=FileStorageServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  启动时（`@PostConstruct`）确保 root 及 `uploads/reports/chunks/backups` 存在且可写，否则启动失败；使用 `Files.createDirectories`、`MessageDigest.getInstance("SHA-256")`；路径校验用 `root.resolve(rel).normalize()` 后 `startsWith(root)`；删除统一走 `archiveAndRemove`（不直接删）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=FileStorageServiceTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add safe file storage service under configurable root"`

### Task 8：维护批次与运维文件 API（上传/粘贴/编辑/删除/版本）

**覆盖需求**：SY-10～SY-15、SY-1A、SY-1B、SY-1C、SY-1D（上传文本部分）
**文件**：
- Create: `.../modules/ops/{entity/OpsBatch.java, entity/OpsFile.java, entity/OpsFileVersion.java, mapper/*, service/OpsBatchService.java, service/OpsFileService.java, controller/OpsBatchController.java, controller/OpsFileController.java, dto/*}`
- Test: `.../modules/ops/OpsFileControllerTest.java`

**接口**：
- `GET/POST/PUT /api/ops/batches`（按 `systemId` 过滤）；`GET /api/ops/batches/{id}/files`（含 `archivedCount/totalCount`）。
- `POST /api/ops/batches/{id}/files`：`multipart/form-data`（`file` + `categoryId, periodId, captureWindow, remark`）或 JSON 粘贴 `{fileName, categoryId, periodId, captureWindow, remark, content}`；响应 `OpsFileView`（`id, fileName, version, status, sizeBytes, checksumSha256, storagePath`）。
- `GET /api/ops/files/{id}`、`GET /api/ops/files/{id}/content`（返回文本内容）、`PUT /api/ops/files/{id}`（`{content?, remark?}` → `version+1` 并写 `ops_file_version`）、`DELETE /api/ops/files/{id}`（二次确认由前端负责；后端置 `deleted=1` 并 `archiveAndRemove`）、`GET /api/ops/files/{id}/versions`。
- `POST /api/ops/files/{id}/parse`（P1，PDF/docx/xlsx 调 core 解析；core 无工具时返回 501 `DOC_PARSE_UNAVAILABLE`）。
- 写操作 `@RequireRole(OPS_ENGINEER, ADMIN)`。

- [ ] **Step 1：写失败测试**
  上传文本 → 文件落 `uploads/<tenant>/<systemCode>/<batchId>/<fileId>_v1_<safeName>`、库中 `storage_path` 为相对路径、状态 `pending`；粘贴正文同样落盘；不支持的扩展名 415、超限 413；编辑后 `version=2` 且 `ops_file_version` 两条、旧版本文件仍在；删除后 `deleted=1` 且原件进入 `backups/`；批次列表返回 `archivedCount/totalCount`；跨租户访问 404。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=OpsFileControllerTest test` → FAIL。
- [ ] **Step 3：实现**
  Controller 接收 `MultipartFile` 或 JSON；Service 调 `FileStorageService`；`ops_file_version` 每次新建版本前写入上一版快照；`content` 读取走 `resolveSafe`；状态只允许 `pending↔analyzing↔archived/error`（非法迁移抛 409）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=OpsFileControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add ops batch and file management APIs"`

### Task 9：前端基础壳（布局、路由、主题、API 封装、基础组件、Vitest）

**覆盖需求**：UI-01～UI-08（基础）、§6.3 布局与主题、§6.1 简洁性
**文件**：
- Modify: `web-caption-vue/package.json`（deps 加 `echarts`；devDeps 加 `vitest`、`@vue/test-utils`、`jsdom`；scripts 加 `"test": "vitest run"`）、`web-caption-vue/vite.config.ts`（vitest 配置 `environment: 'jsdom'`、alias `@`）
- Create: `web-caption-vue/src/layouts/MainLayout.vue`、`src/styles/theme.css`、`src/components/common/{PageHeader,StatusTag,SkeletonBlock,EmptyState,MetricCard,EvidenceDrawer,BaseChart}.vue`、`src/utils/format.ts`、`src/types/capacity.ts`、`src/api/{system,ops,analysis,forecast,config,cockpit}.ts`（先定义函数签名，后端接口按后续 Task 对齐）
- Modify: `src/router/index.ts`（新增 `/cockpit`、`/systems`、`/systems/:systemId`、`/forecast`、`/config` 路由及 `meta.roles` 守卫，默认重定向 `/cockpit`）、`src/api/http.ts`（补 `httpPut`、`httpDelete`、`httpUpload`）、`src/App.vue`
- Test: `src/utils/format.test.ts`、`src/components/common/MetricCard.spec.ts`

**接口**：
- `formatTime(ms: number): string`、`formatSaturation(v: number): string`（`-1 → '—'`）、`formatBytes(n: number): string`。
- `MetricCard` props `{title: string; metrics: {label: string; value: string; status: HealthStatus | 'missing'}[]; summary?: string}`，只渲染前 3 个指标。
- `StatusTag` props `{status: HealthStatus | 'missing'}`，四态文案与颜色统一。
- `MainLayout` 左导航 4 项（根据 `authStore.user.role` 过滤），顶栏含面包屑、全局检索输入、主题切换按钮；主题切换写 `document.documentElement.dataset.theme` 与 `localStorage.caption_theme`。

- [ ] **Step 1：写失败测试**
  `format.test.ts`：`formatSaturation(-1)==='—'`、`formatTime(0)` 返回本地时间字符串；`MetricCard.spec.ts`：传入 5 个指标仅渲染 3 个、summary 渲染一句话结论；`StatusTag` 四态渲染对应 class。
- [ ] **Step 2：安装依赖并运行失败**
  Run: `pnpm install --offline`（如缺包再 `pnpm install`）；`pnpm test` → FAIL（组件不存在）。
- [ ] **Step 3：实现**
  `theme.css` 定义深/浅两套 CSS 变量与状态色；`http.ts` 补齐方法并保持 401 跳转；`BaseChart.vue` 用 `echarts/core` 按需注册；`router` 守卫：未登录跳 `/login`，角色不匹配跳 `/cockpit`。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → 全部 PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add main layout, theme, common components and vitest"`

### Task 10：前端纳管系统中心（系统列表、接入抽屉、批次与文件投喂）

**覆盖需求**：SY-01～SY-04、SY-10～SY-19、SY-1A～SY-1D（UI）、UI-01～UI-05
**文件**：
- Create: `web-caption-vue/src/views/SystemsView.vue`、`src/stores/system.ts`、`src/components/system/{SystemEditorDrawer,BatchPanel,FileUploadDialog,FileEditorDrawer}.vue`
- Modify: `src/api/{system,ops}.ts`
- Test: `src/stores/system.spec.ts`

**接口**：
- `useSystemStore`：`systems`、`current`、`loading`、`loadSystems()`、`selectSystem(id)`、`saveSystem(payload)`、`loadBatches(systemId)`、`uploadFile(batchId, form)`、`updateFile(id, payload)`、`deleteFile(id)`。
- `SystemsView` 布局：左侧系统列表（名称/状态标签/健康分），右侧当前系统详情（顶栏「新建批次」主按钮；批次折叠列表 → 文件表 → 文件操作）。系统接入抽屉：必填 ≤6（名称、编码、业务线、等级、负责人），架构描述与指标勾选放第二段；高级项折叠。

- [ ] **Step 1：写失败测试**
  `system.spec.ts`（mock `fetch`）：`loadSystems` 成功写入列表；失败时 `error` 有值且 `loading=false`；`uploadFile` 成功后刷新当前批次文件列表；空列表返回 `[]`。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现页面与 store**
  所有数据走真实接口；加载用 `SkeletonBlock`、空态用 `EmptyState`、错误 `ElMessage` + 重试；文件上传对话框支持「上传文件 / 粘贴正文」两个页签；删除文件前 `ElMessageBox.confirm`；不在组件内写死任何示例数据。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add systems center with batch and file feeding"`

### Task 11：前端配置中心（指标/时期/类目、Skill、模型引擎三页签）

**覆盖需求**：CF-01～CF-04、CF-10～CF-13（UI）、CF-20～CF-27（UI）、UI-06
**文件**：
- Create: `web-caption-vue/src/views/ConfigView.vue`、`src/stores/config.ts`、`src/components/config/{MetricDictionaryPanel,PeriodCategoryPanel,SkillPanel,SkillSandboxDrawer,ModelRoutingPanel,TokenUsagePanel}.vue`
- Modify: `src/api/config.ts`
- Test: `src/components/config/ConfigView.spec.ts`

**接口**：
- `ConfigView` 用 `el-tabs` 三页签并与 `route.query.tab`（`metrics|skills|models`）同步。
- `ModelRoutingPanel`：列表不显示密钥，仅显示「已配置/未配置」；编辑弹窗 `apiKey` 输入框 placeholder「留空保持不变」；Ping 按钮调 `POST /api/config/models/{id}/ping` 显示 `latencyMs`/失败原因；环节路由、预算设置折叠在「高级设置」；Token 用量区按时间范围展示。
- `SkillPanel`：版本历史抽屉、发布（变更说明必填）、回滚确认；沙箱抽屉粘贴文本 → SSE 展示编译 Prompt、切片元数据、原始输出（不归档）。

- [ ] **Step 1：写失败测试**
  `ConfigView.spec.ts`：切换页签同步 query；`ModelRoutingPanel` 渲染中不出现任何 `apiKey` 明文文本；`SkillPanel` 回滚按钮触发确认后调用回滚接口。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  指标表：必选指标行禁用删除按钮、仅阈值可编辑；类目绑定 Skill 下拉；所有保存成功后 `ElMessage.success` 并刷新；错误展示后端 `message`。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add config center tabs for dictionary, skills and models"`

### 阶段二 M2：单文件体检与归档

### Task 12：分析编排核心（CoreAgentClient、PromptAssembler、Parser、Executor、单文件 SSE 接口）

**覆盖需求**：SY-20、SY-21、SY-22、SY-26、SY-28、SY-29、SY-30、SY-31、SY-32、CF-13（沙箱）、PRD 4.1～4.6
**文件**：
- Create: `.../modules/analysis/client/{CoreAgentClient.java, AgentEvent.java, RunOutcome.java}`、`.../modules/analysis/prompt/{AnalysisMode.java, AnalysisTaskSpec.java, PromptAssembler.java}`、`.../modules/analysis/parse/{AnalysisResultParser.java, AnalysisResultInvalidException.java}`、`.../modules/analysis/service/{AgentRunExecutor.java, AnalysisOrchestrator.java, AnalysisSseSink.java}`、`.../modules/analysis/controller/AnalysisController.java`
- Modify: `.../modules/analysis/...（Task 13 的实体在下一步创建，本任务先落库字段所需的 mapper 接口占位或直接建实体）`
- Test: `.../modules/analysis/AnalysisResultParserTest.java`、`.../modules/analysis/AgentRunExecutorTest.java`、`.../modules/analysis/AnalysisControllerTest.java`

**接口**：
- `CoreAgentClient`：`String createSession(String workspaceKey)`、`Flux<AgentEvent> runStream(String sessionId, String input)`、`void cancel(String runId)`、`String resume(String runId, long afterSeqNo)`；复用 `AgentProxyService` 的 Header 注入（`X-Internal-Token/X-User-Id/X-Tenant-Id`），SSE 解析为 `AgentEvent`。
- `AnalysisResultParser.parse(AnalysisMode mode, String rawText): JsonNode`；校验规则见 3.4。
- `AgentRunExecutor.execute(AnalysisTaskSpec spec, AnalysisSseSink sink): RunOutcome`：建会话 → 发流 → 转发事件 → 汇总最终 JSON → 解析 → 失败修复重试 ≤2 → 返回 `RunOutcome(success, resultJson, sessionId, runId, errorCode, errorMessage)`；全程捕获 `Cancellation`。
- `AnalysisOrchestrator.runSingleFile(long fileId, CurrentUser user, AnalysisSseSink sink)`：CAS `pending/error → analyzing`（否则 409 `ANALYSIS_CONFLICT`）；成功后调用 Task 13 的 `ReportArchiveService.archiveSingleFile(...)` 并更新 `managed_system` 快照；失败置 `error`。
- `POST /api/analysis/files/{fileId}/run`（produces `text/event-stream`，`@RequireRole(OPS_ENGINEER, ADMIN)`）、`POST /api/analysis/runs/{runId}/cancel`、`GET /api/analysis/files/{fileId}/status`（返回 `{status, runId, sessionId, analysisId, errorMsg}`）。
- `POST /api/config/skills/{skillId}/sandbox`（SSE，`SANDBOX_RAW`，不归档、不改文件状态）。

- [ ] **Step 1：写失败测试**
  Parser：合法 JSON（含 `json` 代码围栏）解析成功；缺 `healthScore` 抛 `AnalysisResultInvalidException` 且 errors 含字段名；`status=missing` 但 `saturationPct=50` 判非法；`missing` 且 `saturationPct=-1` 且 `extractedValue="未在文本中检出"` 合法；`topBottlenecks` 4 项判非法。Executor（MockWebServer SSE）：首轮输出非法、第二轮合法 → 成功且共 2 次请求；连续 3 次非法 → `errorCode=ANALYSIS_OUTPUT_INVALID`；SSE 7 类事件按原信封转发。Controller：重复发起 409；成功后 `ops_file.status=archived`、生成报告（Task 13）；取消后 `ops_file.status=pending`。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=AnalysisResultParserTest,AgentRunExecutorTest,AnalysisControllerTest test` → FAIL。
- [ ] **Step 3：实现**
  `CoreAgentClient` 用 `WebClient` 以 `ServerSentEvent<String>` 解析（`event` 名 + `data` JSON 信封）；`PromptAssembler` 拼装「渲染后的 Skill 模板 + 系统信息 + 指标清单 + 文件相对路径 `storage_path` + 输出 Schema + missing 规则 + 证据要求 + 禁止编造」；文件正文不内联进 Prompt，要求智能体用 `read_workspace_file` 读取相对路径（core 的 `WORKSPACE_ROOTS` 包含 `caption.file.root`）。SSE 控制器用 `StreamingResponseBody` 零缓冲写出并 `flush`。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=AnalysisResultParserTest,AgentRunExecutorTest,AnalysisControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add agent run executor and single-file analysis orchestration"`

### Task 13：报告归档、容量台账、趋势查询、重分析对比与导出

**覆盖需求**：SY-23（数据基础）、SY-25、SY-30、SY-33、SY-34（后端）、SY-35（后端）、CK-04（数据来源）
**文件**：
- Create: `.../modules/analysis/entity/{AnalysisReport.java, ReportMetricRow.java, CapacityLedgerEntry.java}`、`.../modules/analysis/mapper/*`、`.../modules/analysis/service/{ReportArchiveService.java, ReportQueryService.java, ReportDiffService.java}`、`.../modules/analysis/controller/ReportController.java`
- Test: `.../modules/analysis/ReportArchiveServiceTest.java`、`ReportQueryServiceTest.java`

**接口**：
- `long ReportArchiveService.archiveSingleFile(AnalysisTaskSpec spec, JsonNode result, RunOutcome outcome, CurrentUser user)`（`@Transactional`）：插入 `analysis_report`（`analysis_mode=SINGLE_FILE`、`file_version`）、`report_metric_row`、`capacity_ledger_entry`（仅 `status != missing`）；更新 `ops_file(status=archived, analysis_id)`；更新 `managed_system(health_score, status, bottleneck_summary, last_analyzed_at)`；写审计 `analysis_archive`。
- `GET /api/analysis/reports?systemId=&periodId=&categoryId=&mode=`；`GET /api/analysis/reports/{id}`（含 metricRows）；`GET /api/analysis/reports/{id}/export`（写 `<root>/reports/<tenant>/<systemCode>/<reportId>.md` 并返回 Markdown）；`GET /api/analysis/reports/{id}/diff/{otherId}` → `{healthScoreDelta, rows:[{code,name,oldValue,newValue,oldStatus,newStatus,saturationDelta}]}`；`GET /api/analysis/ledger/trend?systemId=&metricCode=&from=&to=` → 按 `recorded_at` 升序的 `{recordedAt, rawValue, numericValue, saturationPct, status, reportId}[]`。
- 读取接口对所有登录角色开放（租户隔离）；导出写文件。

- [ ] **Step 1：写失败测试**
  归档：报告、指标行、台账写入成功，`missing` 行不写台账；同文件重分析产生第二条台账记录且第一条保留；`managed_system.health_score` 更新；趋势接口按时间升序返回；diff 正确计算 `healthScoreDelta` 与每行变化；导出文件位于 `reports/<tenant>/<systemCode>/` 且内容等于 `markdownReport`；跨租户报告 404。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=ReportArchiveServiceTest,ReportQueryServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  归档时用 `ObjectMapper` 遍历 `extractedMetrics`；`numericValue` 用正则提取首个数值（解析失败 NULL）；`recorded_at` 取报告 `create_time`；diff 以 `code` 为键对齐；所有查询带 `tenant_id`。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=ReportArchiveServiceTest,ReportQueryServiceTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add report archive, capacity ledger, trend and diff APIs"`

### Task 14：前端报告与体检交互（流式过程、证据折叠、指标对照表、趋势、对比、导出）

**覆盖需求**：SY-20、SY-21、SY-25、SY-26、SY-27、SY-34、SY-35、UI-01、UI-04、UI-05
**文件**：
- Create: `web-caption-vue/src/components/system/{ReportDrawer,MetricTrendPanel,ReportDiffDrawer}.vue`
- Modify: `web-caption-vue/src/views/SystemsView.vue`、`src/stores/system.ts`、`src/api/analysis.ts`
- Test: `src/components/system/ReportDrawer.spec.ts`

**接口**：
- `analyzeFile(fileId: number, onEvent: (e: AgentEvent) => void, signal?: AbortSignal): Promise<void>`（fetch + ReadableStream 解析 SSE，沿用 `api/agent.ts` 的解析方式）。
- `ReportDrawer` props `{reportId: number | null}`：顶部结论区（健康分、状态、一句话结论、Top 瓶颈）；「指标对照表」表格（状态标签、饱和度、证据列默认折叠为图标，点击打开 `EvidenceDrawer` 显示 `evidenceNote` 与阈值）；底部「切片元数据」折叠；操作：导出 Markdown、设为基线（Task 16 接入）、对比旧报告（Task 13 diff）。
- 分析进行中：文件行显示局部 loading 与当前阶段（thinking/tool_call 等事件摘要），可取消；失败行展示 `errorMsg` 与「重试」按钮。

- [ ] **Step 1：写失败测试**
  `ReportDrawer.spec.ts`：渲染 `missing` 指标显示「未检出」标签；证据列默认不展示全文，点击后显示；导出按钮调用 `exportReport`；加载失败展示重试按钮。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  复用 `StatusTag`/`SkeletonBlock`/`EvidenceDrawer`；长文本 `line-clamp` 截断可展开；趋势面板用 `BaseChart` 画折线并叠加 warn/crit 阈值参考线（来自指标定义）。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add analysis streaming, report drawer, trend and diff views"`

### Task 15：分析取消、断线恢复与并发互斥联调

**覆盖需求**：SY-31、SY-32、SY-26、PRD 4.5 限流
**文件**：
- Create: `.../modules/analysis/service/AnalysisRateLimiter.java`
- Modify: `.../modules/analysis/service/AnalysisOrchestrator.java`（取消回退状态、重复发起 409）、`.../modules/analysis/controller/AnalysisController.java`、`web-caption-vue/src/api/analysis.ts`（`resumeAnalysis(fileId)`）
- Test: `.../modules/analysis/AnalysisControllerTest.java` 追加用例、`web-caption-vue/src/api/analysis.spec.ts`

**接口**：
- 取消：`POST /api/analysis/runs/{runId}/cancel` → 调 core cancel → `ops_file.status=pending`、清空 `current_run_id`、写审计 `analysis_cancel`；不产生报告。
- 恢复：前端 `resumeAnalysis(fileId)`：先取 `GET /api/analysis/files/{fileId}/status` 得 `runId`，再调已有 `GET /api/agent/runs/{runId}/resume?after_seq_no=N` 补发事件；若状态已 `archived` 直接刷新报告。
- 限流：`AnalysisRateLimiter.tryAcquire(long userId)` 按 `caption.analysis.max-concurrent-per-user`（默认 2）与 `max-concurrent-global`（默认 8）计数，超限抛 429 + `Retry-After` 头；运行终态（成功/失败/取消）在 `finally` 中释放。

- [ ] **Step 1：写失败测试**
  取消后文件状态 `pending` 且无 `analysis_report` 记录；`analyzing` 期间再次 `POST /run` 返回 409；取消后再次发起允许；同一用户并发超过 2 个分析请求时第 3 个返回 429 且含 `Retry-After`，前序任务结束后可再次发起；前端 `resumeAnalysis` 在 `status=archived` 时不调用 resume 接口而直接返回报告 id。
- [ ] **Step 2：运行验证失败**
  Run: 后端 `mvn -q -Dtest=AnalysisControllerTest test`、前端 `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  CAS 更新用 `UpdateWrapper` 带 `in(status, pending, error)` 条件并检查影响行数；取消接口校验 `ops_file.current_run_id == runId`；前端断线后以 `lastSeqNo` 调 resume 并合并事件。
- [ ] **Step 4：运行验证通过**
  Run: 后端 `mvn -q -Dtest=AnalysisControllerTest test` → PASS；前端 `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add analysis cancel, resume and concurrency guard"`

---

### 阶段三 M3：基线与对比

### Task 16：时期基线（合并分析、设为/取消唯一基线）

**覆盖需求**：SY-23、SY-24、CF-11（基线 Skill）
**文件**：
- Create: `.../modules/baseline/{entity/PeriodBaseline.java, mapper/PeriodBaselineMapper.java, service/BaselineService.java, controller/BaselineController.java, dto/*}`、`.../modules/analysis/service/BaselineOrchestrator.java`
- Test: `.../modules/baseline/BaselineServiceTest.java`、`.../modules/analysis/BaselineOrchestratorTest.java`

**接口**：
- `POST /api/analysis/baselines/run`（SSE，`@RequireRole(OPS_ENGINEER, ADMIN)`）body `{systemId, periodId, reportIds: number[]}`：校验所选报告同系统同时期且 `status=archived`；用 `SKILL_PERIOD_BASELINE_BUILD` 的 `PERIOD_BASELINE` 模式调 `AgentRunExecutor`；成功后归档报告（`category_id='BASELINE_SUMMARY'`、`is_baseline=0`、`result_json` 含 `baselineMetrics`）。
- `POST /api/analysis/reports/{id}/baseline`（OPS/ADMIN）：事务内将同 `(tenant, system, period)` 的其它报告 `is_baseline=0`、其它 `period_baseline.is_current=0`；插入/更新 `period_baseline`（`is_current=1`、从 `result_json.baselineMetrics` 与报告字段取值）；报告 `is_baseline=1`；写审计 `baseline_set`。若存在既往 `CAPACITY_FORECAST` 记录，按 3.7 计算回测偏差写审计（FC-22）。
- `DELETE /api/analysis/reports/{id}/baseline`：清除 `is_baseline` 与对应 `period_baseline.is_current=0`。
- `GET /api/analysis/baselines?systemId=`：返回当前 `is_current=1` 基线列表。

- [ ] **Step 1：写失败测试**
  两次为同系统同时期不同报告设基线后，仅最后一份 `is_baseline=1` 且 `period_baseline` 仅一条 `is_current=1`；基线字段（`peakTps/cpuPct/...`）正确落库；取消基线后 `is_current=0`；跨时期报告组合请求 400；基线合并结果归档为 `BASELINE_SUMMARY`。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=BaselineServiceTest,BaselineOrchestratorTest test` → FAIL。
- [ ] **Step 3：实现**
  `BaselineService.setBaseline` 用 `@Transactional` + `synchronized`/数据库行锁（`SELECT ... FOR UPDATE` 经 MyBatis-Plus `last("FOR UPDATE")`）保证并发下唯一；`BaselineOrchestrator` 复用 `PromptAssembler` 生成报告摘要上下文（报告 id/标题/健康分/Top 瓶颈/指标行摘要）。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=BaselineServiceTest,BaselineOrchestratorTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add period baseline merge analysis and unique baseline"`

### Task 17：跨时期对比（MULTI_PERIOD_COMPARE）

**覆盖需求**：FC-01、FC-02、FC-03、FC-17
**文件**：
- Create: `.../modules/forecast/compare/{entity/CompareRun.java, mapper/CompareRunMapper.java, service/CompareService.java, service/CompareOrchestrator.java, controller/CompareController.java, dto/*}`
- Test: `.../modules/forecast/CompareServiceTest.java`

**接口**：
- `POST /api/forecast/compare`（SSE，`@RequireRole(ARCHITECT, ADMIN)`）body `{systemId, periodIds: number[]}`（2～4 个）：取各时期当前基线摘要，用 `SKILL_MULTI_PERIOD_COMPARE` + `MULTI_PERIOD_COMPARE` 调 `AgentRunExecutor`；成功后归档 `analysis_report(category_id='PERIOD_COMPARE', file_id NULL)` 并写 `compare_run(period_ids, result_json, markdown_report)`；失败不落库。
- `GET /api/forecast/compares?systemId=`、`GET /api/forecast/compares/{id}`。

- [ ] **Step 1：写失败测试**
  1 个时期返回 400；2 个时期执行成功，`compare_run` 与 `analysis_report` 各 1 条且报告 `file_id` 为空；`result_json` 含 `degradationSignals` 数组；core 返回非法 JSON 时不产生归档并返回错误。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=CompareServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  复用 `AgentRunExecutor` 与 `AnalysisResultParser`（`MULTI_PERIOD_COMPARE` 校验 `degradationSignals` 为数组）；基线缺失时返回 400 `BASELINE_MISSING` 并列出缺失时期。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=CompareServiceTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add multi-period comparison orchestration"`

### Task 18：前端基线与跨时期对比页面

**覆盖需求**：FC-01、FC-02、FC-03、FC-17（UI）、SY-23、SY-24（UI）
**文件**：
- Create: `web-caption-vue/src/components/forecast/ComparePanel.vue`
- Modify: `web-caption-vue/src/views/ForecastView.vue`（顶部 `el-tabs`：「跨时期对比 / 容量推演」）、`src/components/system/ReportDrawer.vue`（「设为基线 / 取消基线」按钮）、`src/api/forecast.ts`、`src/stores/system.ts`
- Test: `src/components/forecast/ComparePanel.spec.ts`

**接口**：
- `ComparePanel`：系统下拉 + 时期多选（2～4，超限禁用）+ 「开始对比」主按钮；结果区：缩放结论一句话、退化信号表（组件/TPS 倍率/资源倍率/诊断/严重度）、趋势图（`BaseChart` 多折线）、Markdown 报告折叠查看、导出。
- `runCompare(systemId, periodIds, onEvent)` SSE 调用；失败 `ElMessage.error`。

- [ ] **Step 1：写失败测试**
  `ComparePanel.spec.ts`：选择 1 个时期时「开始对比」禁用；退化信号表按 `degradationSignals` 渲染行数；严重度使用 `StatusTag`。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  结果区遵循简洁性：首屏只显示结论 + 退化信号表；趋势图与 Markdown 放折叠面板；不使用静态数据。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add baseline actions and multi-period comparison page"`

### 阶段四 M4：推演、预案与预警

### Task 19：容量推演（CAPACITY_FORECAST、三情景、置信度、倒计时回写）

**覆盖需求**：FC-10～FC-17、FC-20、FC-21
**文件**：
- Create: `.../modules/forecast/forecast/{entity/ForecastRun.java, mapper/ForecastRunMapper.java, service/ForecastService.java, service/ForecastOrchestrator.java, controller/ForecastController.java, dto/ForecastRequest.java}`
- Test: `.../modules/forecast/ForecastServiceTest.java`、`ForecastOrchestratorTest.java`

**接口**：
- `POST /api/forecast/run`（SSE，`@RequireRole(ARCHITECT, ADMIN)`）body `{systemId, baselinePeriodId, countdownId?, eventName, growthMode: OVERALL|QUERY|ACCOUNT|TARGET_TPS, growthValue?, targetTps?, targetConcurrency?, architectureChange?, scenarioFloatPct?}`。
- 校验：`growthMode=TARGET_TPS` 时 `targetTps>0`；否则 `growthValue>0`；`baselinePeriodId` 必须为当前 `is_current=1` 基线；`scenarioFloatPct` 缺省取 `caption_setting.forecast.scenario_float_pct`（20）。
- 执行：`SKILL_CAPACITY_FORECAST` + `CAPACITY_FORECAST` 模式；Prompt 中给出三情景倍率：基准 = 目标倍率，乐观 = 目标倍率 ×(1 − f)，悲观 = 目标倍率 ×(1 + f)，并要求 `scenarios` 含 `optimistic|baseline|pessimistic` 三项（每项 `{key, multiplier, predictedOverallScore, predictedStatus, firstBreachComponent, peakSaturationPct}`）、`assumptions` 非空、`confidence ∈ high|medium|low`。
- 归档：`analysis_report(category_id='CAPACITY_FORECAST', file_id NULL)` + `forecast_run`；回写 `special_event_countdown`（按 `countdownId`，否则按 `systemId + event_name` 匹配）：`predicted_saturation_pct` = 基准情景峰值饱和度、`status` = `predictedStatus`、`has_playbook=1`（FC-16）。
- 置信度降级：若基线报告缺失或基线 `create_time` 早于 `now − forecast.baseline_stale_days×86_400_000`，强制 `confidence='low'`、`confidence_reason='基线缺失/陈旧'`。
- `GET /api/forecast/runs?systemId=`、`GET /api/forecast/runs/{id}`。

- [ ] **Step 1：写失败测试**
  正常推演：归档 `analysis_report` 与 `forecast_run`，倒计时被回写（`has_playbook=1`）；无匹配倒计时时传 `countdownId=null` 也可归档；基线超过 30 天 → `confidence='low'` 且 `confidence_reason` 非空；`scenarios` 缺 `pessimistic` → 解析失败走修复/报错；`growthMode=TARGET_TPS` 缺 `targetTps` 返回 400；基线非当前 400。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=ForecastServiceTest,ForecastOrchestratorTest test` → FAIL。
- [ ] **Step 3：实现**
  复用 `AgentRunExecutor` 与 `AnalysisResultParser`；新增 `ForecastResultValidator` 校验 `scenarios`、`kneeCurvePoints` 长度 ≥6、`playbook` 四段字段齐全；回写倒计时在归档事务内完成并写审计 `forecast_run`。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=ForecastServiceTest,ForecastOrchestratorTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add capacity forecast with scenarios, confidence and countdown write-back"`

### Task 20：预警中心（倒计时、预警规则、每日评估、风险待办、回测）

**覆盖需求**：FC-18、FC-19、FC-22、CK-07（后端）、FC-16（倒计时 CRUD）
**文件**：
- Create: `.../modules/forecast/alert/{entity/SpecialEventCountdown.java, entity/AlertRule.java, entity/AlertTodo.java, mapper/*, service/CountdownService.java, service/AlertRuleService.java, service/AlertEvaluationService.java, scheduler/AlertScheduler.java, controller/AlertController.java, dto/*}`
- Test: `.../modules/forecast/AlertEvaluationServiceTest.java`、`AlertControllerTest.java`

**接口**：
- `GET/POST/PUT/DELETE /api/forecast/countdowns`（写 ARCHITECT/ADMIN；视图含计算字段 `daysRemaining`）；`GET/POST/PUT/DELETE /api/forecast/alert-rules`（ADMIN）；`GET /api/forecast/todos?status=open`；`POST /api/forecast/todos/{id}/close`；`POST /api/forecast/evaluate-alerts`（ARCHITECT/ADMIN）。
- `int AlertEvaluationService.evaluateAll(long nowMs)`：按 3.7 规则生成 `alert_todo`，返回新增条数；幂等。
- `AlertScheduler`：`@Scheduled(cron = "0 5 0 * * *", zone = "Asia/Shanghai")` 调 `evaluateAll(System.currentTimeMillis())`。

- [ ] **Step 1：写失败测试**
  倒计时 5 天后、饱和度 92、`hasPlaybook=0`，存在规则 `dayThreshold=7, saturationThreshold=85, requireMissingPlaybook=1` → 生成 1 条待办；再次评估不新增（唯一键）；`hasPlaybook=1` 时该规则不命中；`enabled=0` 规则不命中；关闭待办后 `status=closed`；`daysRemaining` 按 `target_date` 计算正确。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=AlertEvaluationServiceTest,AlertControllerTest test` → FAIL。
- [ ] **Step 3：实现**
  唯一键冲突捕获 `DuplicateKeyException` 视为跳过；`@EnableScheduling` 加在启动类或配置类；写审计 `alert_trigger/alert_close`；租户隔离。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=AlertEvaluationServiceTest,AlertControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add countdown alert rules, scheduler and risk todos"`

### Task 21：前端推演页、倒计时与预警规则 UI

**覆盖需求**：FC-10～FC-22（UI）、UI-01、UI-02、UI-05
**文件**：
- Create: `web-caption-vue/src/components/forecast/{ForecastForm,ForecastResultTabs,ScenarioTable,KneeCurveChart,CountdownDrawer,AlertRulePanel}.vue`
- Modify: `web-caption-vue/src/views/ForecastView.vue`、`src/api/forecast.ts`
- Test: `src/components/forecast/ForecastResultTabs.spec.ts`

**接口**：
- `ForecastForm`：系统、基准时期基线、事项（可从倒计时带入）、增长模式（4 选 1）、倍率或目标 TPS、架构变更（折叠高级项）、情景浮动（折叠，默认 20）。
- `ForecastResultTabs`：两个 Tab「容量结论 / 应急预案」；容量结论含预测分/状态、首击穿点、指标推演表、三情景对比表、拐点曲线（`KneeCurveChart`）；应急预案含 T-7 扩容、T0 降级、红线阈值表、雪崩止血 SOP；顶部显示置信度标签，`low` 时展示警告条与 `confidenceReason`；假设清单折叠展示。
- `CountdownDrawer` / `AlertRulePanel` 挂载在推演页「倒计时与预警」折叠区或抽屉。

- [ ] **Step 1：写失败测试**
  `ForecastResultTabs.spec.ts`：切换 Tab 显示对应内容；`confidence='low'` 渲染警告条与原因；`ScenarioTable` 渲染 3 行情景；拐点曲线数据点少于 6 时组件给出占位而不报错。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  表单校验：目标 TPS 模式必填 `targetTps`；结果区主操作唯一（「归档/导出」），其余为次按钮；加载中显示局部骨架，不遮挡整页。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add forecast page with scenarios, knee curve and alert management"`

### 阶段五 M5：指挥舱、交付与客户端

### Task 22：指挥舱聚合 API（系统卡片、倒计时、风险待办、审计流、全局检索）

**覆盖需求**：CK-01、CK-02、CK-03、CK-04、CK-05、CK-07（后端）
**文件**：
- Create: `.../modules/cockpit/{controller/CockpitController.java, service/CockpitService.java, dto/*}`
- Test: `.../modules/cockpit/CockpitControllerTest.java`

**接口**：
- `GET /api/cockpit/overview` → `{systems: SystemCard[], countdowns: CountdownView[], riskTodos: TodoView[]}`；`SystemCard` 含 `id,name,code,businessLine,tier,healthScore,status,snapshotMetrics(≤3),bottleneckSummary,lastAnalyzedAt`；`snapshotMetrics` 取该系统中最新报告的健康分/饱和度最高的 3 个指标（无报告时为空数组）。
- `GET /api/cockpit/search?q=`（q ≥1 字符）→ `{systems: [...], reports: [...]}`，按名称/编码/报告标题模糊匹配，各限 10 条。
- `GET /api/cockpit/activities?limit=20` → 最近审计流（时间、操作人、系统名、动作、时期、状态、关联报告 id），倒序。

- [ ] **Step 1：写失败测试**
  overview 仅返回当前租户数据；无报告系统的 `snapshotMetrics` 为空数组；search 命中系统编码与报告标题；activities 按时间倒序且 limit 生效；OPS 也可读。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=CockpitControllerTest test` → FAIL。
- [ ] **Step 3：实现**
  使用 mapper 联表/多次查询聚合，避免 N+1 明显放大（系统列表一次查报告/台账后内存分组）；所有查询带租户条件。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=CockpitControllerTest test` → PASS；`mvn -q test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add cockpit overview, search and activity APIs"`

### Task 23：前端指挥舱页面与全局检索

**覆盖需求**：CK-01～CK-07（UI）、UI-01～UI-05
**文件**：
- Create: `web-caption-vue/src/views/CockpitView.vue`、`src/components/cockpit/{SystemHealthCard,CountdownPanel,RiskTodoPanel,ActivityFeed}.vue`
- Modify: `web-caption-vue/src/layouts/MainLayout.vue`（全局检索下拉结果）、`src/api/cockpit.ts`
- Test: `src/components/cockpit/CockpitPanels.spec.ts`

**接口**：
- `SystemHealthCard`：名称/编码/业务线/等级/健康分/状态 + ≤3 快照指标 + 一句话瓶颈摘要 + 最近分析时间；点击跳 `/systems/:id`。
- `CountdownPanel`：事项名、剩余天数、目标系统、目标倍率、预测饱和度、状态、是否有预案；点击跳 `/forecast?tab=forecast&systemId=&countdownId=&multiplier=`。
- `RiskTodoPanel`：待办列表 + 「标记已处置」按钮（调关闭接口后局部刷新）；点击携带上下文跳转推演页。
- `ActivityFeed`：最近分析活动，点击跳转对应报告（若有 `reportId` 则在系统页打开报告抽屉）。

- [ ] **Step 1：写失败测试**
  `CockpitPanels.spec.ts`：`SystemHealthCard` 仅渲染 3 个快照指标；`CountdownPanel` 点击发出带 `systemId/countdownId/multiplier` 的跳转；`RiskTodoPanel` 点击处置调用关闭接口。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  指挥舱首屏三栏克制布局：左/中系统卡片网格、右侧倒计时与风险待办；活动流折叠在底部；空态 `EmptyState`；骨架屏加载。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-web): add cockpit page with countdowns, risk todos and global search"`

### Task 24：端到端验证、保留策略与部署脚本

**覆盖需求**：PRD §5 非功能（性能/可靠性/安全/审计/生命周期/部署）、§7.4、§7.5、§9 验收清单
**文件**：
- Create: `.../modules/ops/service/RetentionCleanupJob.java`（每日 02:30：清理 `chunks/` 下过期目录；按 `caption.file.retention-days`（默认 365）将过期报告/原件复制到 `backups/` 并标记 `deleted=1`，写审计；不直接永久删除）、`app-caption/docs/智能容量指挥官部署手册.md`
- Modify: `java-caption-server/src/main/resources/application.yml`（`caption.file.*`、`caption.analysis.max-concurrent-per-user: 2`、`caption.analysis.max-concurrent-global: 8`、`caption.analysis.rate-limit-wait-seconds: 30`）、`app-caption/deploy/*`（构建脚本输出 `bin/server/win/`、`bin/web/win/`；nginx 配置确认 SSE 关闭缓冲与 gzip）、`app-caption/README.md`
- Test: `.../modules/ops/RetentionCleanupJobTest.java`

**接口**：
- 限流：`AnalysisRateLimiter`（Task 15 引入，本任务固化配置）——单用户并发超过 `max-concurrent-per-user` 或全局超过 `max-concurrent-global` 时返回 429 + `Retry-After` 头；任务结束释放许可。
- 部署：`D:\app\app-agent-core`、`D:\app\java-caption-server`、`D:\app\web-caption-vue`；数据根 `D:\data\caption`；core 仅监听 `127.0.0.1`；后台以 `CAPTION_FILE_ROOT`、`CAPTION_SECRET_KEY`、`AGENT_CORE_INTERNAL_TOKEN` 环境变量启动。

- [ ] **Step 1：写失败测试**
  `RetentionCleanupJobTest`：过期 `chunks/<runId>/` 被清理；超过保留期的文件被复制到 `backups/` 且 `deleted=1`；未过期文件不动；审计记录写入。限流测试：单用户第 3 个并发请求返回 429 且含 `Retry-After`。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=RetentionCleanupJobTest,AnalysisControllerTest test` → FAIL。
- [ ] **Step 3：实现与脚本更新**
  实现清理任务与限流器；更新 `application.yml` 与 `.example` 配置样例（不含真实密钥）；补齐 `deploy/build-server-win.ps1`、`build-web-win.ps1` 输出路径；部署手册写明环境变量、目录权限、启动顺序（MySQL → core → server → nginx/web）。
- [ ] **Step 4：全量验证**
  Run: 后端 `mvn -q test`；前端 `pnpm test`、`pnpm typecheck`、`pnpm build`；构建脚本生成 `bin/server/win/*.jar` 与 `bin/web/win/*`；以临时 `CAPTION_FILE_ROOT` 启动 jar 后 `GET /api/health` 返回 `code=0`。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add retention cleanup, rate limit config and deployment scripts"`

### Part B：桌面客户端（`app-caption-client`）

### Task 25：客户端业务落地（SQLite V2 迁移、IPC 业务接口、本地/远端分析链路、渲染层页面）

**覆盖需求**：CL-01、CL-02、CL-03、CL-04、AU-05
**文件**：
- Create: `app-caption-client/src/main/db/migrations/sqlite/V2__init_business.sql`（业务表 SQLite 镜像：`managed_system/system_metric_binding/metric_definition/business_period/file_category/ops_batch/ops_file/analysis_report/report_metric_row/capacity_ledger_entry/period_baseline/skill_definition/skill_revision/model_routing/special_event_countdown/alert_rule/alert_todo`；时间 `INTEGER`、布尔 `INTEGER`）、`src/main/ipc/businessHandlers.ts`、`src/main/services/{localBusinessService.ts, remoteBusinessService.ts}`
- Modify: `src/main/db/migrator.ts`（注册 V2）、`src/main/ipc/registerHandlers.ts`、`src/preload/index.ts`（暴露 `window.caption.*` 受限通道，严禁通用 SQL/Shell/任意 FS）、`src/renderer/api/{localBusiness.ts, remoteBusiness.ts}`、`src/renderer/views/*`（新增指挥舱/系统/推演/配置四个页面，复用 Web 的业务语义与简洁性总则，组件独立实现）
- Test: `app-caption-client/tests/businessMigration.test.ts`、`src/main/services/localBusinessService.test.ts`

**接口**：
- IPC 通道（仅白名单）：`caption:systems:list/save`、`caption:ops:listBatches/uploadFile/updateFile`、`caption:analysis:run/cancel/status`、`caption:forecast:listCountdowns`、`caption:config:listMetrics`、`caption:settings:get/setRemoteMode`。
- 本地模式：主进程以一次性 `AGENT_CORE_TOKEN` 启动内嵌 core（client 模式，仅 `127.0.0.1`），分析调用 core `/api/v1/runs/stream`；本地文件必须位于用户授权目录白名单内（复用 `pathGuard`）；写/删/执行操作经 `approval` 事件弹窗确认。
- 远端模式：`remoteMode={enabled:boolean, baseUrl:string}` 保存于 `safeStorage`；开启后业务接口与 SSE 转发到远端 `app-caption` 后端（复用 Web 登录态）。

- [ ] **Step 1：写失败测试**
  `businessMigration.test.ts`：内存 SQLite 执行 V1→V2 后表齐全、版本记录为 2；重复执行不报错。`localBusinessService.test.ts`：未授权目录上传被拒绝；分析调用 core client 且带一次性 Token；远端模式下请求命中配置的 `baseUrl`。
- [ ] **Step 2：运行验证失败**
  Run: `pnpm test` → FAIL。
- [ ] **Step 3：实现**
  `caption_db.sqlite` 仅主进程读写，渲染层经 IPC；`agent_core_db.sqlite` 由 Python 独占，主进程只传绝对路径；本地迁移前自动备份到 `<userData>/backups/`（保留最近 3 份）；页面遵循 PRD 6.1 简洁性总则。
- [ ] **Step 4：运行验证通过**
  Run: `pnpm test`、`pnpm typecheck`、`pnpm build` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-client): add local business storage, IPC and analysis flow"`

### Task 26：客户端打包与冒烟验证

**覆盖需求**：CL-01～CL-04、AU-05、PRD §7.5
**文件**：
- Modify: `app-caption-client/deploy/build-client-win.ps1`、`electron-builder.yml`、`app-caption-client/README.md`
- Create: `app-caption-client/scripts/smoke-client-win.ps1`

**接口**：
- 打包产物输出 `app-caption-client/bin/client/win/`；安装包内 `resources/agent-core` 为 PyInstaller `--onedir` 产物；首次启动在 `<userData>/db/` 创建 `caption_db.sqlite` 与 `agent_core_db.sqlite`。

- [ ] **Step 1：冒烟脚本（失败）**
  `smoke-client-win.ps1` 启动应用后断言：`<userData>/db/` 两个库存在且 `schema_migrations` 版本正确；本地 core 端口仅绑定 `127.0.0.1`；无 `AGENT_CORE_TOKEN` 的请求返回 401；远端模式切换后 `/api/health` 探测成功。
- [ ] **Step 2：运行验证失败**
  Run: `powershell -ExecutionPolicy Bypass -File deploy/build-client-win.ps1` 后运行冒烟脚本 → FAIL（尚未接入）。
- [ ] **Step 3：更新打包脚本与文档**
  确保同步最新 core 产物（`sync-agent-core-win.ps1`）、迁移脚本随包分发；README 写明本地/远端模式与授权目录配置。
- [ ] **Step 4：运行验证通过**
  Run: 构建脚本 + 冒烟脚本 → PASS；`pnpm test`、`pnpm typecheck` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption-client): finalize packaging and smoke test"`

### Task 27（P2，可延后）：Skill 评测回归

**覆盖需求**：CF-14（P2）
**文件**：
- Create: `.../modules/dictionary/skill/service/SkillEvalService.java`、`.../modules/dictionary/skill/controller/SkillEvalController.java`
- Test: `.../modules/dictionary/SkillEvalServiceTest.java`

**接口**：
- `POST /api/config/skills/{id}/eval`（ADMIN）body `{candidateVersion, baselineVersion, samples:[{name, text}]}`（≤10 条，不落盘、不归档）：分别以两个版本模板经 `AgentRunExecutor`（`SANDBOX_RAW` 模式）试跑，返回 `{samples:[{name, oldHealthScore, newHealthScore, oldHitRate, newHitRate, oldMissingCount, newMissingCount}], summary}`。
- 不引入新表；评测结果仅响应返回并写审计 `skill_eval`。

- [ ] **Step 1：写失败测试**
  两个样本、两版本 → 返回 2 行对比；样本数 >10 返回 400；任一版本不存在 404。
- [ ] **Step 2：运行验证失败**
  Run: `mvn -q -Dtest=SkillEvalServiceTest test` → FAIL。
- [ ] **Step 3：实现**
  复用 `AgentRunExecutor` 与 `AnalysisResultParser`；命中率 = 非 missing 指标数 / 指标总数。
- [ ] **Step 4：运行验证通过**
  Run: `mvn -q -Dtest=SkillEvalServiceTest test` → PASS。
- [ ] **Step 5：Commit**
  `git commit -m "feat(caption): add skill evaluation regression endpoint"`

---

## 五、需求覆盖追踪（PRD v1.4 → Task）

| 需求域 | 需求编号 | 负责任务 |
| --- | --- | --- |
| 指挥舱 | CK-01～CK-03、CK-06 | Task 22、23 |
| 指挥舱 | CK-04、CK-05 | Task 13、22、23 |
| 指挥舱 | CK-07 | Task 20、22、23 |
| 系统接入 | SY-01～SY-04 | Task 6、10 |
| 文件投喂 | SY-10～SY-15、SY-1A～SY-1D | Task 7、8、10 |
| 智能分析 | SY-20～SY-22、SY-26、SY-28～SY-32 | Task 12、15 |
| 智能分析 | SY-23、SY-24 | Task 16、18 |
| 智能分析 | SY-25、SY-27、SY-33～SY-35 | Task 13、14、16、18 |
| 跨时期对比 | FC-01～FC-03、FC-17 | Task 17、18 |
| 容量推演 | FC-10～FC-17 | Task 19、21 |
| 容量推演 | FC-20、FC-21 | Task 19、21 |
| 预警与回测 | FC-18、FC-19、FC-22 | Task 20、21 |
| 配置-字典 | CF-01～CF-04 | Task 1、3、11 |
| 配置-Skill | CF-10～CF-13 | Task 1、4、11、12 |
| 配置-Skill | CF-14（P2） | Task 27 |
| 配置-模型 | CF-20～CF-23 | Task 5、11 |
| 配置-模型 | CF-24～CF-27 | Task 5、11（依赖 D1/D2 降级） |
| 鉴权权限 | AU-01～AU-04 | Task 2 + 各 Controller |
| 鉴权权限 | AU-05 | Task 25、26 |
| 桌面客户端 | CL-01～CL-04 | Task 25、26 |
| 界面简洁 | UI-01～UI-08 | Task 9、10、11、14、18、21、23 |
| 分析契约 | PRD 4.1～4.6 | Task 12、13、16、17、19 |
| 非功能 | 性能/可靠性/安全/审计/生命周期/部署 | Task 7、12、13、20、24 |

## 六、自检清单（Self-Review）

1. **规格覆盖**：PRD 十二章逐节核对，所有 P0/P1/P2 需求编号均在上表映射到任务；无遗漏项；P2 项（CF-14、CF-27、FC-22）已在 Task 27 / Task 5 / Task 20 落位。
2. **步骤可执行性**：每个 Task 均有「写失败测试 → 运行验证失败 → 实现 → 运行验证通过 → Commit」五步，命令与预期结果明确；无「TBD / 适当处理」类空步骤。
3. **命名一致性**：`AgentRunExecutor.execute(AnalysisTaskSpec, AnalysisSseSink)`、`CoreAgentClient`、`AnalysisResultParser.parse(AnalysisMode, String)`、`ReportArchiveService.archiveSingleFile(...)`、`FileStorageService.store(...)`、`TenantGuard.requireSameTenant(...)` 在各任务中引用一致；表名与 3.1 一致。
4. **评审关注点归属**：路径穿越 → Task 7；模型输出不合规 → Task 12；并发/取消/恢复 → Task 12、15；跨租户/越权 → Task 2；基线唯一/陈旧输入 → Task 16、19。
5. **比例与边界**：计划只锁定执行者无法自行决定的内容（表结构、接口签名、路由、状态机、测试断言），未展开业务实现全文；客户端独立实现但共享协议语义，与 PRD「前端独立演进」一致。

## 七、风险与待评审决策

| # | 事项 | 当前决策 / 处理 | 影响 |
| --- | --- | --- | --- |
| 1 | PRD CF-01 写「23 项通用必选」，原型为 12 必选 + 11 行业模板 | 按 PRD 全部 `is_mandatory=1`；若评审改回原型语义，仅调整 V2 种子数据，不改结构 | 低 |
| 2 | core 尚未提供 D1～D4（环节路由、usage、切片/解析工具、Ping 端点） | app-caption 通过 `CoreAgentClient` 适配层按「缺省降级行为」执行，不阻塞主链路；建议在 `app-agent-core` 单独排期扩展计划 | 中（影响 CF-24～27 完整体验与 SY-22 超长文件质量） |
| 3 | 预警通知渠道 | 本期仅站内风险待办（指挥舱）；邮件/IM 二期 | 低 |
| 4 | 容量台账粒度 | 每次分析一条（含重分析追加），趋势按 `recorded_at` 展示；保留期与清理策略由 Task 24 清理任务统一执行 | 低 |
| 5 | PDF/docx/xlsx 解析 | 依赖 core 文档解析工具（D3）；未就绪时 `/parse` 返回 501，界面提示明确 | 中 |
| 6 | 模型 Ping 由后台直连模型端点 | 仅发送 `max_tokens=1` 的连通性请求，不做分析推理；若要求全部经 core，可切换为 D4 端点，接口签名不变 | 低 |
| 7 | 数据隔离粒度 | 采用租户级共享 + 角色功能权限（与 PRD 开放问题 8 建议一致）；`created_by` 记录归属；系统级 ACL 二期 | 中 |
| 8 | 分析并发限流 | 单用户默认 2、全局默认 8，超限 429 + `Retry-After`；配置可在 `application.yml` 调整 | 低 |
| 9 | 测试数据库 | 沿用脚手架 H2 MySQL 模式 + `schema-test.sql`，Flyway 脚本本身通过 `FlywayMigrationTest` 静态断言 + 本地 MySQL 联调验证 | 低 |

---

> **执行交接**：计划完成后请先评审本文件与 PRD v1.4 的一致性（尤其第七节第 1、2、7 条）。评审通过后从 Task 1 开始按序执行；每完成一个 Task 更新勾选并本地提交，不推送远端。

