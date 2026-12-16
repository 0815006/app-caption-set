# app-caption-set 全局 AI 协作规范（Codex / Antigravity 强制遵循）

本文件是整个工作空间的顶层规则（唯一事实来源 SSOT），子工程 `AGENTS.md` 在其基础上叠加局部细则，冲突时以更严格的为准。

## 一、工作空间与架构总览

工作空间 = `app-caption-set` 集合容器，本身不放业务代码，仅收纳三个独立边界的子工程：

| 工程 | 定位 | 技术栈 |
| --- | --- | --- |
| `app-agent-core` | 通用智能体核心底座（双模式：`RUNTIME_MODE=server\|client`） | Python 3.12 (`uv` + `src/` 标准包结构) + FastAPI + OpenAI Agents SDK (`openai-agents`) |
| `app-caption` | AI 容量指挥官 Web 应用（`web-caption-vue` + `java-caption-server`） | Vue 3 + TS + Vite + Element Plus / Java 21 + Spring Boot + MyBatis Plus + Flyway |
| `app-caption-client` | AI 容量指挥官桌面客户端（内嵌 `agent-core` client 模式） | Electron + Vue 3 + TS + better-sqlite3 + PyInstaller (`--onedir`) |

### 调用链路与依赖方向
- **Web 链路**：浏览器 (`web-caption-vue`) → `java-caption-server`（登录鉴权/业务持久化/限流/审计，WebClient 透传 SSE）→ 同机 `127.0.0.1` 的 `app-agent-core` (`server`) → 模型/配置化业务工具/MCP。
- **客户端链路**：渲染层 (独立 Vue 前端) → Electron 主进程托管的本机 `app-agent-core` (`client`)；切换远端模式时直连 `app-caption` 后端入口，地址可配置。
- **单向依赖**：`app-caption` 与 `app-caption-client` 依赖 `app-agent-core`（前者 HTTP/SSE 调用，后者打包产物内嵌）；`app-agent-core` 严禁反向依赖或感知业务工程。
- **前端独立演进**：`web-caption-vue` 与 `app-caption-client` 渲染层各自独立开发与维护，不强制跨工程复用 UI 组件，仅共享协议契约与编码规范。
- **边界封闭**：各工程详细架构见各自根目录 `ARCHITECTURE.md`。工作空间之外的目录（如 `app-agent`、`aicode-v1` 等）一律无关：不参考、不引用、不改动。

## 二、统一协议契约（三工程一致，变更须同步所有消费方）

- **传输与健康检查**：HTTP + SSE；`/health` 供宿主与负载均衡探测就绪；所有转发层（Spring WebClient、Nginx 等）必须关闭响应缓冲与压缩，保障逐块实时渲染。
- **SSE 事件类型**：固定 7 类 `thinking` / `tool_call` / `tool_result` / `approval` / `message` / `error` / `done`。
- **公共信封字段**：事件 JSON 负载统一包含 `session_id`、`run_id`、`seq_no`、`timestamp`（UTC 毫秒时间戳）；`error` 事件统一包含 `code`、`message`、`retryable`。
- **交互闭环能力**：必须具备统一语义端点，覆盖 **会话创建/流式执行**、**任务取消（cancel）**、**人工审批决策回传（approval：`approve`/`reject` + `approval_id`/`run_id`）** 与 **断线恢复/状态查询（resume）**。
- **内部鉴权与用户归属透传**：
  - `server` 模式：`java-caption-server` 校验用户登录态后，携内部 Token 与业务用户归属标识（`user_id`、`tenant_id`）透传给 `127.0.0.1` 的 `app-agent-core`。
  - `client` 模式：Electron 主进程启动子进程时生成随机一次性 `AGENT_CORE_TOKEN` 注入子进程与渲染层，防止本机其他进程越权访问回环端口。

## 三、存储定案与 SQL 迁移规范（双库双载体）

| 库 | 归属 | 存什么 | 载体 |
| --- | --- | --- | --- |
| `agent_core_db` | `app-agent-core` 独占 | 智能体会话上下文、轮次、工具执行轨迹与运行状态（按 `user_id` 标记归属，不存业务用户资料） | 服务端 MySQL / 客户端 SQLite (`agent_core_db.sqlite`) |
| `caption_db` | 业务侧独占（`java-caption-server` / 客户端） | 服务端：用户表、权限、容量业务数据、审计；客户端：本地历史/偏好/草稿 | 服务端 MySQL / 客户端 SQLite (`caption_db.sqlite`) |

### 存储通则
- **双库隔离**：两库各自维护表结构与迁移脚本，严禁跨库外键或直连对方表；跨库仅通过 `session_id` / `run_id` / `user_id` 逻辑关联。
- **时间与布尔类型统一（全工作空间强制）**：
  - **时间字段统一使用 UTC 毫秒时间戳**：MySQL 使用 `BIGINT`，SQLite 使用 `INTEGER`。
  - **布尔字段**：MySQL 使用 `TINYINT(1)`，SQLite 使用 `INTEGER`（`0`/`1`）。
- **方言解耦**：`app-agent-core` 通过配置（`DB_DIALECT` + DSN）切换 SQLite/MySQL，严禁在循环或业务层写死方言语法。
- **客户端路径与单写者**：客户端双库均放 `<userData>/db/`，由主进程创建并传绝对路径，绝不写入安装包目录；坚持单写者原则（`agent_core_db.sqlite` 归 Python 独占，`caption_db.sqlite` 归 Electron 主进程独占，渲染层通过 IPC 读写）。
- **体积与生命周期**：超长工具输出必须截断或摘要入库；制定会话与轨迹清理策略，防止库无限膨胀。

### SQL 迁移通则
- **谁拥有谁维护**：`caption_db` 服务端由 `java-caption-server` 用 Flyway 管理，客户端由主进程用 `better-sqlite3` 执行；`agent_core_db` 由 `app-agent-core` 内置迁移器管理。
- **脚本命名与版本对齐**：统一 Flyway 风格 `V<正整数版本号>__<小写下划线英文描述>.sql`（如 `V1__init_schema.sql`），按方言分目录存放且版本号连续不跳号。双端方言（`mysql/` 与 `sqlite/`）须保持同号对齐；若某版本仅涉及单一方言，另一方言须提交同版本号注释占位脚本（`-- no-op for <dialect>`）以保持版本序列一致。
- **不可篡改与版本表**：已执行脚本严禁修改，变更一律新增下一版本。轻量迁移器统一维护 `schema_migrations` 表（`version` 唯一、`script_name`、`checksum` SHA-256、`executed_at` UTC 毫秒时间戳），校验 checksum 不一致立即阻断。
- **启动迁移与失败阻断**：启动时按版本号升序在事务中执行待跑脚本，任一失败即回滚并阻止服务/客户端带残缺库启动，绝不静默吞错。
- **客户端升级备份**：检测待迁移版本 → 自动备份到 `<userData>/backups/` → 执行迁移；成功清理过期备份（保留最近 3 份），失败阻断启动并保留 `.bak` 供恢复。
- **SQLite 连接强制参数与避坑**：连接强制开启 `PRAGMA journal_mode=WAL`、`busy_timeout=5000`、`foreign_keys=ON`；自增主键用 `INTEGER PRIMARY KEY AUTOINCREMENT`（对应 MySQL `AUTO_INCREMENT`）；索引名全库唯一（统一带表名前缀如 `idx_agent_run_session_id`）；`ALTER TABLE` 受限时走“建新表→导数据→删旧表→重命名”重建流程。

## 四、工程化与脚本规范

- **脚本与产物**：部署/构建脚本放各工程 `deploy/` 目录；本地打包产物输出各工程 `bin/<对象>/<环境>/`，远程部署产物不得污染本地 `bin/`。
- **脚本命名**：采用 `build-<对象>-<环境>.(bat|ps1|sh)` 与 `deploy-<对象>-<环境>.(bat|ps1|sh)`（Windows 用 `.bat`/`.ps1`，Linux 服务端用 `.sh`），禁止模糊的 `build.bat` / `deploy.bat`。
- **忽略清单**：各工程 `.gitignore` 必须排除 `bin/`、`dist/`、`build/`、`target/`、`node_modules/`、`__pycache__/`、`.venv/`、`.pytest_cache/`、`.ruff_cache/`、`*.egg-info/`、`*.sqlite*`、`.env*` 等产物与敏感文件。
- **去配置硬编码与去 Mock 化**：禁止硬编码敏感凭证与本机绝对路径；正式页面禁止残留静态假数据，数据加载在生命周期钩子中调真实接口并配加载反馈；接手旧代码按当前规范无损重构。

## 五、沟通纪律与工具路由

- **沟通语言**：所有思考总结、解释说明与代码注释一律使用**简体中文**（专有名词与代码标识符除外）。
- **最小改动与先对齐**：严格遵循 Minimal Diff，仅改当前任务直接相关代码；跨模块修改、架构调整或需求有歧义时，先输出简短方案与关键疑问确认。
- **文档与技能路由**：
  - 涉及第三方框架/库新版 API 或不确定配置时，优先检索最新官方文档（如 `context7`），严禁凭记忆编造。
  - 开发 Web/桌面页面、管理后台或监控看板时，强制且仅使用 `ui-ux-pro-max` 技能；仅明确制作 PPT/海报/品牌规范时才调用 `slides` / `banner-design` / `brand`。
  - 排查复杂 Bug 遵循 `systematic-debugging`；修改完成后遵循 `verification-before-completion`，运行构建/单测验证通过后再汇报。

## 六、安全红线（严禁越权）

### 1. AI 协作操作红线
- 严禁自动执行 `rm -rf`、`git push --force`、`git reset --hard` 或清空/删除目录操作；需要清理文件时必须先列清单征得同意。
- 严禁读取、打印或修改 `.env`、私钥、证书及生产环境配置文件。
- 严禁执行 `DROP TABLE`、`TRUNCATE` 或无 `WHERE` 条件的 `UPDATE`/`DELETE` SQL。

### 2. 系统运行时安全红线
- 密钥（模型 Key、内部凭证）只留在服务端/Agent 侧配置或系统安全存储中，严禁下发 UI、写入日志或事件流。
- `app-agent-core` `server` 模式：仅监听 `127.0.0.1` 并校验内部 Token，按 `user_id/session_id` 隔离工作目录，禁任意宿主机命令。
- `app-agent-core` `client` 模式：仅限用户授权目录（路径白名单），校验防路径穿越与高危命令参数拦截，写/删/执行命令须发 `approval` 事件经人工确认后方可执行。
