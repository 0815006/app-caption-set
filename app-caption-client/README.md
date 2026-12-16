# app-caption-client

AI 容量指挥官桌面客户端：Electron 主进程 + 独立 Vue 3 渲染层 + 内嵌 app-agent-core（client 模式）。

## 架构要点

- 双库单写者：`<userData>/db/caption_db.sqlite`（主进程 better-sqlite3 独占）与 `<userData>/db/agent_core_db.sqlite`（内嵌 Python 独占）。
- 升级迁移：schema_migrations + SHA-256 校验，升级前备份 `<userData>/backups/`（保留 3 份），失败阻断启动。
- 内嵌 Agent：动态空闲端口 + 一次性随机 AGENT_CORE_TOKEN 注入，/health 就绪后开放交互，退出 taskkill 进程树兜底。
- 双连接形态：本机模式（127.0.0.1 + X-Agent-Token）/ 远端模式（app-caption 地址 + 登录态）。
- 密钥安全：模型 Key 经 safeStorage 加密入库，IPC 只进不出。

## 开发

```powershell
pnpm install
powershell -File deploy/rebuild-native-win.ps1   # better-sqlite3 ABI 对齐
pnpm dev
```

## 验证与打包

```powershell
pnpm typecheck    # 主进程 tsc + 渲染层 vue-tsc（严格无 any）
pnpm test         # Vitest（Electron Node 模式运行，保证原生 ABI 一致）
powershell -File deploy/build-client-win.ps1     # 完整构建 → bin/client/win/
```

打包前需先运行 `../app-agent-core/deploy/build-core-win.ps1` 生成内嵌产物。

架构见 [ARCHITECTURE.md](ARCHITECTURE.md)，规范见 [AGENTS.md](AGENTS.md)。
