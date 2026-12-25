# app-caption

AI 容量指挥官 Web 应用：`web-caption-vue`（Vue 3 + TS + Vite + Element Plus）+ `java-caption-server`（Java 21 + Spring Boot + MyBatis Plus + Flyway）。

## 链路

浏览器 → java-caption-server（登录鉴权/业务持久化/审计，注入 X-Internal-Token 与 X-User-Id）→ 同机 127.0.0.1 的 app-agent-core（server 模式）→ 模型/工具。SSE 全链路零缓冲透传（7 类事件契约见根 AGENTS.md）。

## 后端

```powershell
cd java-caption-server
mvn test          # 单测（H2 MySQL 模式 + MockWebServer）
mvn package       # 打包
```

数据库连接经环境变量注入（CAPTION_DB_URL / CAPTION_DB_USERNAME / CAPTION_DB_PASSWORD），本地示例见 `application-dev.yml.example`（严禁提交真实密钥）。Flyway V1 迁移位于 `src/main/resources/db/migration/mysql/`。

文件根目录统一由 `application.yml` 的 `caption.file.root` 配置，本地默认 `D:\data\caption`；上传原件、报告、解析中间产物和备份都由该根目录派生。智能体通过内部接口 `/internal/agent/files/content` 按 `file_id` 分段读取正文，示例工具配置见 `deploy/tool-config.example.json`。

## 前端

```powershell
cd web-caption-vue
pnpm install
pnpm dev          # 开发（前端 8088，/api 代理至 127.0.0.1:8098）
pnpm typecheck    # vue-tsc 严格类型检查
pnpm build        # 产物 dist/
```

## 构建脚本

- Windows 后端：`deploy/build-server-lan.bat` 或 `build-server-win.ps1` → `bin/caption-server/`，包含 `caption-server.jar`、`CaptionServer.exe`、`CaptionServer.xml`、`startServer.bat`、`stopServer.bat`
- Windows 前端：`deploy/build-web-lan.bat` 或 `build-web-win.ps1` → `bin/caption-web/`，dist 内容直接平铺
- 内网 Nginx：`deploy/nginx-caption-lan.conf`，前端 HTTP `8088`，`/api/` 反代到后端 `8098`
- Linux：`deploy/build-server-linux.sh`、`build-web-linux.sh` → `bin/server/linux/`、`bin/web/linux/`
- 源码压缩：根目录 `package_src.bat` → `caption-source.zip`，排除构建产物与本地敏感配置
- 生产反代参考：`deploy/nginx-caption.conf.example`（proxy_buffering off / gzip off）

架构见 [ARCHITECTURE.md](ARCHITECTURE.md)，规范见 [AGENTS.md](AGENTS.md)。

部署、环境变量、目录权限与保留策略见 [docs/智能容量指挥官部署手册.md](docs/智能容量指挥官部署手册.md)。
