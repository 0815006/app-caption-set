# app-caption 脚手架搭建实施计划

> **适用范围**：AI 容量指挥官 Web 应用工程 `app-caption`（包含 `java-caption-server` 后端与 `web-caption-vue` 前端两个子模块）。
> **上级依据**：集合根 [AGENTS.md](../../AGENTS.md)、本工程 [AGENTS.md](../AGENTS.md)、本工程 [ARCHITECTURE.md](../ARCHITECTURE.md)。
> **状态**：待执行（脚手架阶段，聚焦认证、业务持久化骨架与 `app-agent-core` SSE 透传最小闭环）。

---

## 一、目标与边界

### 1.1 脚手架目标
1. **`java-caption-server`（Java 21 / Spring Boot / MyBatis Plus / Flyway）**：
   - 初始化 Maven 标准工程，启用 Java 21 虚拟线程、统一响应包装 `Result<T>` 与 `@RestControllerAdvice` 全局异常处理。
   - 落地 `caption_db`（MySQL 8.4）Flyway `V1` 迁移脚本（`sys_user`、`caption_session_ref`、`caption_audit_log`，全部采用 `BIGINT` UTC 毫秒时间戳与 `TINYINT(1)` 布尔字段）。
   - 落地登录鉴权（JWT / Session Token 校验）与对同机 `127.0.0.1` `app-agent-core` 的受控代理：注入 `X-Internal-Token`、`X-User-Id`、`X-Tenant-Id`，通过 `WebClient` 逐块透传 7 类 SSE 事件（关闭缓冲与压缩），打通会话创建、流式对话、取消、审批回传、断线恢复与健康检查。
2. **`web-caption-vue`（Vue 3 + TS + Vite + Element Plus + `pnpm`）**：
   - 初始化严格 TypeScript（禁止 `any`、Options API）的 `<script setup>` 前端工程骨架。
   - 落地 `src/api/` 协议客户端与 `fetch` SSE 流式解析器，构建登录页、基础会话工作台壳、7 类事件渲染（思考/工具调用/结果/审批弹窗/消息/错误/完成）与停止/恢复控制。
3. **工程化交付**：提供 `deploy/` 下的分环境构建脚本，本地产物输出至 `bin/server/` 与 `bin/web/`，后端单元测试与前端 `typecheck` / `build` 全部通过。

### 1.2 脚手架边界（本阶段不做）
- 不实现复杂容量模型解析、离线文本拆解与多维图表业务页面（后续作为业务模块及配置化 HTTP Tool / MCP 接入）。
- 不引入跨工程共享组件包（`web-caption-vue` 与 `app-caption-client` 渲染层保持独立演进）。
- 正式界面不残留静态假数据：所有页面数据均通过真实 API（或联调未就绪时提示明确加载/空态）驱动。

---

## 二、环境前置检查（当前宿主机探测结果）

1. **JDK 21 与 `PATH` 顺序差异**：宿主机 `mvn -version` 已指向 `Java 21.0.10`（Eclipse Adoptium），但直接执行 `java -version` 命中了 `1.8.0_221`；执行本地运行或编写 `.ps1`/`.bat` 脚本时，须显式使用 `%JAVA_HOME%\bin\java` 或调整 `PATH` 将 JDK 21 置顶。
2. **Node / pnpm**：已就绪 `node v24.14.0` 与 `pnpm 11.13.0`；Windows 下 `pnpm` 读取用户 `.npmrc` 若出现权限提示告警，可在项目内配置隔离的 `.npmrc` 或忽略非阻断告警。
3. **MySQL 8.4 实例**：开发联调与 Flyway 启动前需准备可连接的 MySQL 8.4 库（`utf8mb4`），连接配置通过环境变量或本地未入库 Profile 注入，严禁将密码提交至仓库。

---

## 三、目标目录结构

```text
app-caption/
├── .gitignore                              # 排除 target/ node_modules/ dist/ bin/ .env* *.log
├── README.md
├── docs/
│   └── 脚手架plan.md
├── deploy/
│   ├── build-server-win.ps1                # Maven 打包后端 JAR 输出至 bin/server/win/
│   ├── build-server-linux.sh               # Linux 服务端构建输出至 bin/server/linux/
│   ├── build-web-win.ps1                   # pnpm build 前端产物输出至 bin/web/win/
│   ├── build-web-linux.sh                  # Linux 前端构建输出至 bin/web/linux/
│   └── nginx-caption.conf.example          # 生产反代参考（关闭 proxy_buffering / gzip 对 SSE 的缓冲）
├── java-caption-server/
│   ├── pom.xml                             # Spring Boot 3.x + MyBatis Plus BOM + jsqlparser + Flyway MySQL + WebFlux(WebClient)
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/caption/server/
│   │   │   │   ├── CaptionServerApplication.java
│   │   │   │   ├── common/
│   │   │   │   │   ├── api/                # Result<T> 统一响应体、ErrorCode
│   │   │   │   │   ├── exception/          # BizException 与 GlobalExceptionHandler
│   │   │   │   │   └── time/               # UtcClock（统一输出 UTC 毫秒时间戳）
│   │   │   │   ├── config/
│   │   │   │   │   ├── AgentCoreProperties.java    # baseUrl(127.0.0.1)、internalToken、超时配置
│   │   │   │   │   ├── WebClientConfig.java        # 非缓冲 Reactor Netty WebClient
│   │   │   │   │   ├── MyBatisPlusConfig.java      # 分页/审计字段（create_time/update_time 毫秒填充）
│   │   │   │   │   └── SecurityConfig.java         # 登录拦截器/JWT 鉴权 + 虚拟线程设置
│   │   │   │   ├── modules/
│   │   │   │   │   ├── auth/               # 登录/当前用户骨架（controller/service/mapper/entity）
│   │   │   │   │   ├── agent/              # 透传代理（controller/service）：sessions、runs/stream、cancel、approval、resume
│   │   │   │   │   └── audit/              # caption_audit_log 写入服务
│   │   │   └── resources/
│   │   │       ├── application.yml                 # 虚拟线程开关、MyBatis Plus、Flyway、Web 日志脱敏
│   │   │       ├── application-dev.yml.example     # 本地开发配置示例（占位符，无真实密钥）
│   │   │       └── db/migration/mysql/
│   │   │           └── V1__init_caption_db.sql     # sys_user / caption_session_ref / caption_audit_log
│   │   └── test/
│   │       ├── java/com/caption/server/
│   │       │   ├── AgentProxyControllerTest.java   # MockWebServer 验证 X-Internal-Token、X-User-Id 注入与 SSE 逐块透传
│   │       │   ├── AuthControllerTest.java         # 登录与未授权拦截测试
│   │       │   └── FlywayMigrationTest.java        # V1 脚本语法与基础约束验证
│   │       └── resources/
│   │           └── application-test.yml
└── web-caption-vue/
    ├── package.json                        # Vue 3 + Vite + TS + Element Plus + vue-tsc
    ├── pnpm-lock.yaml                      # 入库锁定
    ├── tsconfig.json                       # strict: true, noImplicitAny: true
    ├── vite.config.ts                      # /api 本地代理至 java-caption-server（关闭缓冲）
    ├── .env.example                        # VITE_API_BASE_URL=/api
    └── src/
        ├── main.ts
        ├── App.vue
        ├── router/                         # 路由守卫（未登录跳转 /login）
        ├── stores/                         # Pinia（auth 状态与当前会话状态）
        ├── types/
        │   └── agent.ts                    # 7 类 SSE 事件与信封 TS 联合类型（无 any）
        ├── api/
        │   ├── http.ts                     # 统一请求封装（自动带认证头、统一错误提示）
        │   ├── auth.ts                     # 登录/注销/用户信息接口
        │   └── agent.ts                    # sessions、streamRun(fetch ReadableStream SSE)、cancelRun、submitApproval、resumeRun
        ├── views/
        │   ├── LoginView.vue               # 登录页（调用真实 auth API，带 loading/error 反馈）
        │   └── WorkspaceView.vue           # 对话工作台骨架（会话列表 + 流式输出 + 停止/恢复）
        └── components/
            ├── AgentEventTimeline.vue      # 7 类事件卡片渲染子组件
            └── ApprovalDialog.vue          # 人工审批确认弹窗子组件
```

---

## 四、跨端协议与数据库设计细节

### 4.1 后端代理路由与透传映射
`java-caption-server` 校验前端用户身份（解析 `UserContext(userId, tenantId)`）后，向 `http://127.0.0.1:<core-port>` 透传请求并强制注入/覆盖以下 Header（禁止采信前端传入的伪造 `X-User-Id`）：
- `X-Internal-Token`: `${agent-core.internal-token}`
- `X-User-Id`: `<当前登录用户主键>`
- `X-Tenant-Id`: `<当前租户标识>`

对外路由映射：
- `GET /api/health` → 汇总后端状态与 `app-agent-core` `/health` 探测结果
- `POST /api/auth/login`、`GET /api/auth/me`
- `POST /api/agent/sessions` → 透传至 `/api/v1/sessions` 并落库 `caption_session_ref`
- `POST /api/agent/runs/stream` → `WebClient` 透传至 `/api/v1/runs/stream`，响应头强制 `Content-Type: text/event-stream`、`Cache-Control: no-cache`、`X-Accel-Buffering: no`，`MediaType.TEXT_EVENT_STREAM` 逐块 `Flux<ServerSentEvent<String>>`（或 `Flux<DataBuffer>` 原样零缓冲转发）
- `POST /api/agent/runs/{runId}/cancel` → 透传 `/api/v1/runs/{runId}/cancel` + 记录审计
- `POST /api/agent/runs/{runId}/approval` → 透传 `/api/v1/runs/{runId}/approval` + 记录审计
- `GET /api/agent/runs/{runId}/resume` → 透传 `/api/v1/runs/{runId}/resume`

### 4.2 `caption_db` V1 表结构（MySQL 8.4）
全部采用 `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci`、时间全用 `BIGINT`（UTC 毫秒）：
- `sys_user`：`id`（BIGINT PK AUTO_INCREMENT）、`username`（唯一）、`password_hash`、`display_name`、`tenant_id`、`enabled`（`TINYINT(1)`）、`create_time`、`update_time`
- `caption_session_ref`：`id`（PK）、`session_id`（唯一，逻辑关联 `agent_core_db.agent_session`）、`user_id`（索引）、`tenant_id`、`title`、`last_run_id`、`create_time`、`update_time`
- `caption_audit_log`：`id`（PK）、`user_id`（索引）、`action`、`target_type`、`target_id`、`session_id`、`run_id`、`result_status`、`detail_summary`、`create_time`

---

## 五、分步实施任务清单

### Task 1：初始化 `java-caption-server` Maven 骨架与数据库迁移
- [ ] **Step 1**：创建 `java-caption-server/pom.xml`：
  - Parent：`spring-boot-starter-parent`（3.4.x）；`<java.version>21</java.version>`；
  - 引入 `com.baomidou:mybatis-plus-bom` 管理版本，并添加 `mybatis-plus-spring-boot3-starter`、`mybatis-plus-jsqlparser`（JDK 11+ 专用）；
  - 添加 `spring-boot-starter-web`、`spring-boot-starter-webflux`（提供 `WebClient`）、`spring-boot-starter-validation`、`flyway-core`、`flyway-mysql`、`mysql-connector-j`、`lombok`；
  - 测试依赖：`spring-boot-starter-test`、`okhttp3:mockwebserver`（测 SSE 透传与 Header 注入）。
- [ ] **Step 2**：编写 `application.yml`：开启 `spring.threads.virtual.enabled: true`，配置 Flyway 路径 `classpath:db/migration/mysql`，关闭 `spring.mvc` 或响应压缩对 SSE 路由的干预。
- [ ] **Step 3**：编写 `V1__init_caption_db.sql`，包含 `sys_user`、`caption_session_ref`、`caption_audit_log` 建表与索引。
- [ ] **Step 4**：编写 `Result<T>`、`BizException`、`GlobalExceptionHandler`、`UtcClock` 与 `MyBatisPlusConfig`（自动填充 `create_time` / `update_time` UTC 毫秒时间戳）。

### Task 2：实现登录鉴权、会话关联与审计基础模块
- [ ] **Step 1**：实现 `sys_user` 实体、Mapper 与 `AuthService`（密码 BCrypt 校验、签发无状态 Token，不返回 `password_hash` 与任何敏感配置）。
- [ ] **Step 2**：实现 `AuthInterceptor` / `UserContext`（ThreadLocal/ScopedValue 隔离当前请求 `userId`、`tenantId`，并在请求结束后清理）。
- [ ] **Step 3**：实现 `CaptionSessionRef` 与 `CaptionAuditLog` 的 Mapper/Service，确保仅存引用 ID，不存高频流式明细。
- [ ] **Step 4**：编写 `AuthControllerTest` 验证登录成功、错误密码拒绝与无 Token 访问受保护接口返回 401。

### Task 3：实现 `app-agent-core` 非缓冲 SSE 透传代理
- [ ] **Step 1**：编写 `AgentCoreProperties`（绑定 `agent-core.base-url` 默认 `http://127.0.0.1:8000`、`internal-token`、`connect-timeout-ms`、`read-timeout-ms`）与 `WebClientConfig`（配置连接池与响应超时，流式请求不设过短整包读取超时）。
- [ ] **Step 2**：实现 `AgentProxyService` 与 `AgentProxyController`：
  - 将 `UserContext.userId` 强制写入 `X-User-Id`，`internalToken` 写入 `X-Internal-Token`；
  - `runs/stream` 使用 `webClient.post()...accept(MediaType.TEXT_EVENT_STREAM).retrieve().bodyToFlux(DataBuffer.class)`（或 `ServerSentEvent<String>`），以 `StreamingResponseBody` / Reactor `Flux` 逐块刷新给浏览器，不积压缓冲；
  - 浏览器断开连接时联动触发取消或释放下游订阅，避免连接泄漏。
- [ ] **Step 3**：编写 `AgentProxyControllerTest`，使用 `MockWebServer` 模拟 `app-agent-core` 分块推送 7 类 SSE 事件，断言下游收到真实 `X-Internal-Token` 与 `X-User-Id`、且前端侧按事件逐条实时收到流数据。

### Task 4：初始化 `web-caption-vue` 前端骨架与 SSE 联调层
> **提示**：进入具体页面 UI 视觉设计与组件编写时，按项目规则加载并遵循 `ui-ux-pro-max` 技能。
- [ ] **Step 1**：使用 `pnpm` 在 `web-caption-vue/` 初始化 Vue 3 + Vite + TS + Element Plus + Pinia + Vue Router 工程，`tsconfig.json` 开启严格模式（禁 `any`）。
- [ ] **Step 2**：编写 `src/types/agent.ts`，精确镜像 7 类 SSE 事件类型（`thinking`、`tool_call`、`tool_result`、`approval`、`message`、`error`、`done`）与公共信封字段。
- [ ] **Step 3**：编写 `src/api/http.ts`、`src/api/auth.ts`、`src/api/agent.ts`：
  - 使用原生 `fetch` + `ReadableStream` + `TextDecoder` 实现带认证头的 POST SSE 解析器（兼容多行 `data:` 与断片拼接，支持 `AbortController` 取消）。
- [ ] **Step 4**：编写 `LoginView.vue`、`WorkspaceView.vue`、`AgentEventTimeline.vue`、`ApprovalDialog.vue` 骨架组件（均使用 `<script setup lang="ts">`），挂载真实接口加载态与错误反馈，无静态假数据。
- [ ] **Step 5**：配置 `vite.config.ts` 开发代理 `/api` 指向 `java-caption-server`。

### Task 5：构建脚本与全量验证门禁
- [ ] **Step 1**：编写 `deploy/build-server-win.ps1`、`deploy/build-server-linux.sh`、`deploy/build-web-win.ps1`、`deploy/build-web-linux.sh` 及 `deploy/nginx-caption.conf.example`（确保 `proxy_buffering off`、`gzip off`），本地构建输出分别落盘至 `bin/server/{win|linux}/` 与 `bin/web/{win|linux}/`。
- [ ] **Step 2**：运行验证命令：
  - 后端：`mvn test`（使用 JDK 21）
  - 前端：`pnpm typecheck`（`vue-tsc --noEmit`）与 `pnpm build`

---

## 六、关键风险与防呆检查点
1. **SSE 缓冲陷阱**：Spring Boot 若启用了 `server.compression.enabled=true` 或 Nginx 开启 `proxy_buffering`，会导致 SSE 攒包卡死。必须在配置与测试中显式关闭压缩与缓冲。
2. **身份伪造防护**：控制器严禁从请求体直接信任前端传来的 `user_id` 透传给 `app-agent-core`，必须由鉴权上下文覆盖 `X-User-Id`。
3. **跨库边界**：`java-caption-server` 仅操作 `caption_db`，严禁配置第二个数据源直连 `agent_core_db`。
