# app-caption-client 顶层架构设计

> AI 容量指挥官桌面客户端（Electron + 独立 Vue 前端 + 内嵌 `app-agent-core`）。本文档为基线架构设计，公共契约与迁移通则见根 [AGENTS.md](../AGENTS.md)。

## 分层结构

| 层 | 职责 |
| --- | --- |
| 渲染层（独立 Vue 3 + TS 前端） | 独立桌面端界面：流式对话/思考/工具状态展示、取消任务、高危动作审批弹窗；通过 `preload` IPC 读写本地业务数据 |
| Electron 主进程（Node.js） | Python 子进程生命周期（空闲端口、`AGENT_CORE_TOKEN` 注入、`/health` 探测、退出清理）、`safeStorage` 密钥托管、`caption_db.sqlite` 单写者仓储与迁移 |
| 内嵌 Python Agent（`app-agent-core` `client` 模式） | PyInstaller `--onedir` 产物放 `extraResources`；监听 `127.0.0.1:动态端口`；校验一次性 Token；操作授权本机目录/命令/MCP |

## 双连接形态

- **连本机（默认）**：渲染层 → 本机内嵌 `app-agent-core`（`client` 模式，携带主进程注入的 `AGENT_CORE_TOKEN`）。
- **连远端**：渲染层 → `app-caption`（`java-caption-server`，走登录态鉴权）→ 服务端 `app-agent-core`（`server` 模式）。
- 连接地址可配置；两种形态共用同一套 HTTP/SSE 协议契约与事件模型，渲染层自身独立演进，不与 Web 端捆绑代码复用。

## 安全与打包边界

- **本地回环防越权**：通过动态端口 + 随机一次性 `AGENT_CORE_TOKEN` 防止本机第三方进程探测并调用内嵌 Agent 服务。
- **工作区与审批流**：限定用户授权目录并防路径穿越；写/删/执行命令先发 `approval` 事件经界面确认。
- **打包交付**：内嵌 Python 优先采用 PyInstaller `--onedir` 模式以降低首次启动解压延迟与杀毒软件误报；原生依赖 `better-sqlite3` 需随 Electron 版本做 ABI 重建验证。

## 存储与迁移设计

- 本地双库（SQLite，时间均存 **UTC 毫秒时间戳 `INTEGER`**）：
  - `<userData>/db/caption_db.sqlite`（主进程 `better-sqlite3` 独占读写 + `schema_migrations` 版本迁移）。
  - `<userData>/db/agent_core_db.sqlite`（内嵌 `app-agent-core` 自管与迁移）。
- 升级流程：检测待执行脚本 → 备份到 `<userData>/backups/`（如 `caption_db_v1_to_v2_<ts>.sqlite.bak`）→ 事务执行迁移；成功清理过期备份（留最近 3 份），失败阻断启动并保留 `.bak`。

## 演进顺序

1. 搭建 Electron 壳 + `preload` IPC + `caption_db.sqlite` 迁移/备份与 `better-sqlite3` 验证。
2. 打通内嵌 `app-agent-core` (`--onedir`) 子进程启停、随机 Token 校验与 `/health` 就绪探测。
3. 实现独立桌面端对话/审批 UI、本机工作区授权与远端/本机连接切换配置。
