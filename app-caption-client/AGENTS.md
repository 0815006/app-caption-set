# app-caption-client 工程规则（叠加集合根 AGENTS.md）

> 公共架构原则、统一协议契约、双库毫秒时间戳及迁移备份通则见集合根 [AGENTS.md](../AGENTS.md)，本文档仅约定桌面客户端增量规范。

## 定位
- AI 容量指挥官 Electron 桌面客户端：独立渲染层（Vue 3 + TS）+ 主进程（Node.js）+ 内嵌 `app-agent-core`（`client` 模式，PyInstaller `--onedir` 产物置于 `extraResources`）。

## 进程、通信与前端规范
- **子进程生命周期**：主进程负责分配动态空闲端口、生成随机一次性 `AGENT_CORE_TOKEN` 并注入环境变量、轮询 `/health` 就绪后再开放交互；`will-quit` / `window-all-closed` 时优雅终止并兜底清理，不留僵尸进程。
- **双模式连接**：本机模式直连 `127.0.0.1:动态端口`（携带一次性 Token），远端模式直连 `app-caption` 后端（走用户登录态鉴权）；连接地址可配置，遵循统一 HTTP/SSE 协议契约。
- **独立渲染层**：本工程渲染层 UI 独立开发维护，不与 `web-caption-vue` 强行复用组件源码，仅保持协议一致并遵循同款 Vue 3 `<script setup>` + TypeScript 规范（推荐 `pnpm`，严禁 `any` 与 Options API，API 集中 `src/api/*.ts`）。
- **主进程职责克制**：只管窗口/系统能力、`userData` 路径、端口与令牌注入、子进程启停及轻量本地数据仓储，不在主进程堆砌重型 AI 或容量业务规则。

## 安全边界
- **能力隔离**：渲染层不直接读写本机文件、不直接执行系统命令、不直接打开数据库。
- **本地 Key 安全**：用户自带模型 Key 必须通过 Electron `safeStorage` API 加密存储，严禁明文散落于配置 JSON 或 SQLite。
- **本机权限边界**：只操作用户明确授权的工作区目录；写/删/执行命令由 Python 侧校验白名单并触发 `approval` 事件，经客户端界面人工确认后方可执行。

## 存储与迁移细则
- **本地双库路径**：均位于 `<userData>/db/`，由主进程创建目录并传递绝对路径，绝不写入安装包目录：
  - `caption_db.sqlite`：归属本客户端（本地历史/偏好/离线草稿/操作记录）。**渲染层通过 `preload` / IPC 调用主进程轻量仓储层读写**，保证主进程单写者。
  - `agent_core_db.sqlite`：归属内嵌 `app-agent-core`，主进程只传 `AGENT_CORE_DB_PATH` 与 `DB_DIALECT=sqlite`。
- **时间类型**：遵循根文档统一标准，时间字段全部存 **UTC 毫秒时间戳（SQLite `INTEGER`）**。
- **迁移器规范**：`caption_db.sqlite` 迁移脚本放 `resources/migrations/caption_db/sqlite/`，由主进程用 `better-sqlite3` 维护统一 `schema_migrations` 表（`version`、`script_name`、`checksum`、`executed_at`），升级前按根文档规范备份至 `<userData>/backups/`（保留最近 3 份），失败阻断启动。
- **原生模块构建**：`better-sqlite3` 须与当前 Electron ABI 对齐（构建流中执行 `electron-rebuild`）。

## 依赖方向
- 单向依赖 `app-agent-core`（打包产物）与 `app-caption`（远端 HTTP 入口），禁止反向依赖或直接跨工程引入源码。

架构详情见本目录 [ARCHITECTURE.md](ARCHITECTURE.md)。
