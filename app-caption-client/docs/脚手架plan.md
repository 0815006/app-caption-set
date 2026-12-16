# app-caption-client 脚手架搭建实施计划

> **适用范围**：AI 容量指挥官桌面客户端 `app-caption-client`（Electron 主进程 + 独立 Vue 3 渲染层 + 内嵌 `app-agent-core` `client` 模式）。
> **上级依据**：集合根 [AGENTS.md](../../AGENTS.md)、本工程 [AGENTS.md](../AGENTS.md)、本工程 [ARCHITECTURE.md](../ARCHITECTURE.md)。
> **状态**：待执行（脚手架阶段，聚焦 Electron 壳、双库单写者迁移、内嵌 Agent 进程托管与双连接形态闭环）。

---

## 一、目标与边界

### 1.1 脚手架目标
1. **Electron 主进程与安全隔离**：
   - 建立 `contextIsolation: true`、`nodeIntegration: false`、`sandbox: true` 的窗口与 `preload` IPC 契约，禁止渲染层直接接触 `fs`、`child_process` 或 SQLite 文件。
   - 实现 `safeStorage` 密钥托管（加密持久化用户自带模型 Key），严禁明文写入配置 JSON 或数据库。
2. **`caption_db.sqlite` 单写者仓储与自动备份迁移器**：
   - 在 `<userData>/db/caption_db.sqlite` 初始化数据库（强制开启 `WAL`、`busy_timeout=5000`、`foreign_keys=ON`），与内嵌 Python 管理的 `<userData>/db/agent_core_db.sqlite` 严格隔离。
   - 落地 `resources/migrations/caption_db/sqlite/V1__init_caption_client.sql` 与基于 `better-sqlite3` 的迁移器（`schema_migrations` + SHA-256 校验 + 升级前 `db.backup()` 至 `<userData>/backups/` 保留最近 3 份，失败阻断启动）。
3. **内嵌 `app-agent-core` 生命周期托管**：
   - 主进程分配本机 `127.0.0.1` 动态空闲端口、生成随机一次性 `AGENT_CORE_TOKEN` 并注入环境变量（同时传 `AGENT_CORE_DB_PATH`、`DB_DIALECT=sqlite`、`WORKSPACE_ROOTS`）。
   - 拉起开发期 `uv run`/Python 入口或打包期 `extraResources/agent-core/`（PyInstaller `--onedir` 产物），轮询 `/health` 就绪后再开放前端交互，退出时优雅终止并兜底清理（防 Windows 僵尸进程）。
4. **独立渲染层（Vue 3 + TS + Vite + Element Plus）**：
   - 独立维护桌面端界面骨架（不与 `web-caption-vue` 共用组件源码包），支持**本机模式**（直连 `127.0.0.1:动态端口` + `AGENT_CORE_TOKEN`）与**远端模式**（直连 `app-caption` 后端地址配置 + 登录态）切换，完整展示 7 类 SSE 事件流、取消与高危动作 `approval` 审批弹窗。
5. **原生依赖 ABI 与安装包构建**：完成 `better-sqlite3` 的 `electron-rebuild` 验证与 `electron-builder` 打包脚本，产物输出至 `bin/client/win/`。

### 1.2 脚手架边界（本阶段不做）
- 不实现复杂业务报表、离线文本大容量解析界面或自动更新服务器搭建。
- 不将 Python 源码直接打包进 Electron 源码目录（`app-agent-core` 仅以构建产物的形式放入 `extraResources`）。
- 不允许在渲染层或主进程中堆砌 AI Agent 循环与容量业务规则。

---

## 二、环境前置检查（当前宿主机探测结果）

1. **Node / pnpm**：已就绪 `node v24.14.0` 与 `pnpm 11.13.0`。
2. **`better-sqlite3` 原生编译环境**：Windows 下执行 `electron-rebuild` 需要本机具备 C++ 构建工具（Visual Studio Build Tools / Desktop development with C++）与 Python；脚手架阶段须首先验证 `better-sqlite3` 编译与在 Electron 主进程内成功 `require` 加载。
3. **依赖 `app-agent-core` 构建产物**：打包测试前需先运行 `app-agent-core/deploy/build-core-win.ps1` 生成 `--onedir` 产物，再拷贝或映射至本工程 `resources/agent-core/`（不把二进制产物提交到 Git）。

---

## 三、目标目录结构

```text
app-caption-client/
├── .gitignore                              # 排除 node_modules/ dist/ build/ release/ bin/ *.sqlite* .env* resources/agent-core/
├── package.json                            # Electron + Vite + Vue 3 + TS + Element Plus + better-sqlite3 + electron-builder + vitest
├── pnpm-lock.yaml                          # 入库锁定
├── tsconfig.json                           # 渲染层 TS 严格配置（strict: true, noImplicitAny: true）
├── tsconfig.node.json                      # 主进程与 preload TS 编译配置
├── electron.vite.config.ts                 # （或 vite.config.ts + 主进程构建配置）统一打包 main/preload/renderer
├── electron-builder.yml                    # extraResources（migrations + agent-core --onedir）打包配置
├── README.md
├── docs/
│   └── 脚手架plan.md
├── deploy/
│   ├── sync-agent-core-win.ps1             # 从 ../app-agent-core/bin/core/win/ 同步 --onedir 产物到 resources/agent-core/
│   ├── rebuild-native-win.ps1              # 执行 electron-rebuild 对齐 better-sqlite3 ABI
│   └── build-client-win.ps1                # 完整本地构建输出至 bin/client/win/
├── resources/
│   ├── agent-core/                         # gitignored：存放同步过来的 app-agent-core --onedir 产物
│   └── migrations/
│       └── caption_db/
│           └── sqlite/
│               └── V1__init_caption_client.sql   # 客户端本地表（BIGINT/INTEGER UTC 毫秒时间戳）
├── src/
│   ├── main/
│   │   ├── index.ts                        # Electron app 生命周期：单实例锁、迁移、拉起 Agent、建窗、will-quit 清理
│   │   ├── paths.ts                        # <userData>/db/ 与 <userData>/backups/ 路径解析（绝不写安装目录）
│   │   ├── db/
│   │   │   ├── connection.ts               # better-sqlite3 连接初始化（PRAGMA WAL/busy_timeout=5000/foreign_keys=ON）
│   │   │   ├── migrator.ts                 # schema_migrations 校验、db.backup() 升级备份（留3份）、事务迁移失败阻断
│   │   │   └── repository.ts               # 本地偏好、连接配置、会话历史索引、授权目录白名单 CRUD
│   │   ├── security/
│   │   │   └── secretStore.ts              # 基于 Electron safeStorage 的模型 Key 加密存取
│   │   ├── agent/
│   │   │   ├── portFinder.ts               # 分配 127.0.0.1 可用动态空闲端口
│   │   │   ├── processManager.ts           # 生成 AGENT_CORE_TOKEN、启动子进程、/health 轮询、taskkill/SIGTERM 退出清理
│   │   │   └── runtimeConfig.ts            # 返回渲染层所需的本机连接信息（baseUrl + token）或远端配置
│   │   └── ipc/
│   │       └── registerHandlers.ts         # 全部白名单 IPC 通道（db、secrets、workspace dialog、agent runtime info）
│   ├── preload/
│   │   └── index.ts                        # contextBridge.exposeInMainWorld('captionBridge', ...) 强类型桥接
│   └── renderer/
│       ├── index.html
│       ├── main.ts
│       ├── App.vue
│       ├── types/
│       │   ├── bridge.d.ts                 # window.captionBridge 类型声明（无 any）
│       │   └── agent.ts                    # 统一 7 类 SSE 事件与信封类型（与协议契约一致）
│       ├── api/
│       │   ├── agentClient.ts              # 统一本机/远端 HTTP + fetch SSE 解析器（cancel/approval/resume）
│       │   └── localStore.ts               # 通过 captionBridge 调主进程 IPC 读写本地仓储与密钥
│       ├── stores/
│       │   └── connectionStore.ts          # 连接模式（local | remote）、就绪状态、授权目录列表
│       ├── views/
│       │   └── DesktopWorkspaceView.vue    # 独立桌面工作台壳（连接切换、状态栏、流式输出、目录授权入口）
│       └── components/
│           ├── EventStreamPanel.vue        # 7 类 SSE 事件渲染子组件
│           ├── ApprovalModal.vue           # 高危本地操作（写/删/命令执行）人工确认弹窗
│           └── SettingsDrawer.vue          # 本机/远端切换、安全存储模型 Key、授权工作区设置
└── tests/
    ├── main/
    │   ├── migrator.test.ts                # V1 迁移、checksum 校验失败阻断、升级备份保留最近 3 份测试
    │   └── processManager.test.ts          # 端口分配、随机 Token 生成、/health 就绪与退出清理测试
    └── renderer/
        └── agentClient.test.ts             # SSE 解析与本机/远端请求头切换单测
```

---

## 四、关键契约与安全细节

### 4.1 `caption_db.sqlite` V1 表结构（时间全用 SQLite `INTEGER` UTC 毫秒时间戳）
- `schema_migrations`：`version`（`INTEGER PRIMARY KEY`）、`script_name`、`checksum`、`executed_at`
- `client_preference`：`pref_key`（`TEXT PRIMARY KEY`）、`pref_value_json`、`updated_at`
- `authorized_workspace`：`id`（`INTEGER PRIMARY KEY AUTOINCREMENT`）、`dir_path`（唯一）、`alias`、`enabled`（`INTEGER` 0/1）、`created_at`
- `local_session_index`：`session_id`（`TEXT PRIMARY KEY`）、`connection_mode`（`local|remote`）、`title`、`last_run_id`、`created_at`、`updated_at`
- `encrypted_secret`：`secret_key`（`TEXT PRIMARY KEY`）、`cipher_base64`（`safeStorage.encryptString` 密文）、`updated_at`

### 4.2 主进程启动内嵌 `app-agent-core` 环境变量注入清单
主进程拉起 Python 子进程时注入以下变量（不写磁盘配置文件）：
- `RUNTIME_MODE=client`
- `HOST=127.0.0.1`
- `PORT=<动态空闲端口>`
- `AGENT_CORE_TOKEN=<crypto.randomBytes(32).toString('hex')>`
- `DB_DIALECT=sqlite`
- `AGENT_CORE_DB_PATH=<userData>/db/agent_core_db.sqlite`
- `WORKSPACE_ROOTS=<authorized_workspace 中 enabled=1 的路径 JSON 数组>`
- 若存在用户配置的模型 Key（通过 `safeStorage.decryptString` 解密后仅注入子进程内存环境变量，不写入日志）。

### 4.3 `preload` IPC 最小通道清单（严禁暴露通用 SQL / 任意 Shell / 任意 FS）
- `agent:getConnectionInfo()` → 返回当前模式（`local` 或 `remote`）、URL 与本机临时 Token（仅内存持有，不落盘）
- `agent:restartLocal(workspaceRoots?)` → 授权目录变更后重启内嵌 `app-agent-core`
- `workspace:pickDirectory()` → 调用 `dialog.showOpenDialog({ properties: ['openDirectory'] })` 并写入 `authorized_workspace`
- `db:sessions:list()` / `db:sessions:upsert()` / `db:preferences:get()` / `db:preferences:set()`
- `secrets:setModelKey(provider, plainKey)` / `secrets:hasModelKey(provider)`（**禁止提供向渲染层返回明文 Key 的 IPC 接口**）

---

## 五、分步实施任务清单

### Task 1：初始化 Electron + Vite + Vue 3 + TS 工程并验证原生模块
- [ ] **Step 1**：使用 `pnpm` 初始化 `app-caption-client` 依赖：`electron`、`electron-builder`、`electron-vite`（或等效 Vite Electron 集成）、`vue`、`element-plus`、`pinia`、`better-sqlite3`、`@electron/rebuild`、`vitest`、`vue-tsc`。
- [ ] **Step 2**：编写 `deploy/rebuild-native-win.ps1` 并立即运行 `electron-rebuild`，验证 `better-sqlite3` 可在当前 Electron 主进程成功打开内存库并执行 `db.pragma('journal_mode = WAL')`。
- [ ] **Step 3**：编写 `src/main/paths.ts`，创建 `<userData>/db/` 与 `<userData>/backups/` 目录。

### Task 2：实现 `caption_db.sqlite` 迁移器与 `safeStorage` 仓储
- [ ] **Step 1**：编写 `resources/migrations/caption_db/sqlite/V1__init_caption_client.sql`（索引名全库唯一，如 `idx_local_session_index_updated_at`）。
- [ ] **Step 2**：编写 `src/main/db/connection.ts`（强制开启 `WAL`、`busy_timeout=5000`、`foreign_keys=ON`）。
- [ ] **Step 3**：编写 `src/main/db/migrator.ts`：
  - 若存在历史库且检测到待执行迁移脚本，先调用 `await db.backup(backupPath)` 备份至 `<userData>/backups/caption_db_v<from>_to_v<to>_<ts>.sqlite.bak`；
  - 事务内顺序执行新脚本并写入 `schema_migrations`；
  - 成功后清理过期备份（仅保留最近 3 份）；失败即回滚、保留 `.bak` 并抛出致命错误阻止应用继续启动。
- [ ] **Step 4**：编写 `src/main/db/repository.ts` 与 `src/main/security/secretStore.ts`（封装 `safeStorage.isEncryptionAvailable()` 检查与加密存储）。
- [ ] **Step 5**：编写 `tests/main/migrator.test.ts`，覆盖首次建库、checksum 篡改阻断、模拟 V1→V2 备份生成与超过 3 份旧备份自动清理。

### Task 3：实现内嵌 `app-agent-core` 进程托管与生命周期守卫
- [ ] **Step 1**：编写 `src/main/agent/portFinder.ts`（绑定 `127.0.0.1:0` 获取系统空闲端口）。
- [ ] **Step 2**：编写 `src/main/agent/processManager.ts`：
  - 开发态支持指向 `../app-agent-core` 的 `uv run` 启动，生产态固定加载 `path.join(process.resourcesPath, 'agent-core', 'app-agent-core.exe')`；
  - 生成随机 `AGENT_CORE_TOKEN`，注入 `AGENT_CORE_DB_PATH` 与 `DB_DIALECT=sqlite`；
  - 启动后以指数退避轮询 `http://127.0.0.1:<port>/health`（超时可配置且带明确错误提示）；
  - 监听 `app.on('will-quit')` / `window-all-closed` / `process.on('exit')`，优雅结束子进程并在 Windows 下用 `taskkill /pid <pid> /T /F` 兜底清理子进程树。
- [ ] **Step 3**：编写 `tests/main/processManager.test.ts` 验证端口分配、Token 随机性、Mock `/health` 服务就绪探测及退出清理回调。

### Task 4：实现 `preload` IPC 桥接与独立桌面端 Vue 渲染层
> **提示**：进入具体页面 UI 视觉设计与组件编写时，按项目规则加载并遵循 `ui-ux-pro-max` 技能。
- [ ] **Step 1**：编写 `src/main/ipc/registerHandlers.ts` 与 `src/preload/index.ts`，暴露强类型 `captionBridge`（零 `any`）。
- [ ] **Step 2**：编写 `src/renderer/types/agent.ts` 与 `src/renderer/api/agentClient.ts`：支持 `local`（带 `X-Agent-Token` 连 `127.0.0.1:<port>/api/v1/...`）与 `remote`（带登录态连 `app-caption` `/api/agent/...`）双模式无缝切换，共用统一 SSE 解析与 `cancel`/`approval`/`resume` 流程。
- [ ] **Step 3**：编写 `DesktopWorkspaceView.vue`、`EventStreamPanel.vue`、`ApprovalModal.vue`、`SettingsDrawer.vue`（均用 `<script setup lang="ts">`），支持目录授权选择、模型 Key 安全录入（仅提交写入、不回显明文）与连接状态实时反馈。

### Task 5：集成打包配置与端到端冒烟验证
- [ ] **Step 1**：编写 `electron-builder.yml` 与 `deploy/sync-agent-core-win.ps1`、`deploy/build-client-win.ps1`，配置 `extraResources` 包含 `resources/migrations/` 与 `resources/agent-core/`，输出本地包到 `bin/client/win/`。
- [ ] **Step 2**：执行验证门禁：
  - `pnpm typecheck`（`vue-tsc --noEmit` + 主进程 `tsc --noEmit`）
  - `pnpm test`（Vitest 主进程迁移/进程管理与渲染层单测）
  - `pnpm build` 与本地打包后启动桌面端实测：确认 `<userData>/db/caption_db.sqlite` 与 `<userData>/db/agent_core_db.sqlite` 均生成、`/health` 就绪、发送消息流式返回、关闭窗口后任务管理器无残留 `app-agent-core` 进程。

---

## 六、关键风险与防呆检查点
1. **Windows 僵尸进程风险**：PyInstaller `--onedir` 或 `uv run` 拉起后可能存在父子包装进程，退出兜底必须清理进程树，防止下次启动或卸载时占用 `agent_core_db.sqlite` 文件锁。
2. **安装包目录只读风险**：`process.resourcesPath` 在安装后（如 `Program Files`）通常不可写，所有 SQLite 库与备份必须严格使用 `app.getPath('userData')`。
3. **明文密钥泄漏风险**：`secrets:hasModelKey` 仅返回布尔值或脱敏掩码，绝不允许通过 IPC 将解密后的模型 Key 发往渲染层。
