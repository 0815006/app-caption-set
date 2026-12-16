# app-caption 工程规则（叠加集合根 AGENTS.md）

> 公共架构原则、统一协议契约、双库毫秒时间戳规范及安全红线见集合根 [AGENTS.md](../AGENTS.md)，本文档仅约定本工程增量规范。

## 定位
- AI 容量指挥官 Web 应用：`web-caption-vue`（Vue 3 + TS 前端）+ `java-caption-server`（Spring Boot 后端）。
- 容量业务逻辑（用户体系、指标分析、离线容量文本解析、业务规则）全部留在本工程，禁止写入 `app-agent-core`。

## 后端规范（java-caption-server）
- **技术栈与并发**：Java 21（Maven/Gradle）+ Spring Boot + MyBatis Plus + Lombok + Flyway；开启虚拟线程支撑高并发 I/O，统一响应体封装与全局异常处理。
- **MySQL 8.4 规范**：`ENGINE=InnoDB`、`utf8mb4`；时间字段统一使用 **UTC 毫秒时间戳（`BIGINT`）**，审计字段统一 `create_time` / `update_time`；`user_id`、`session_id`、`run_id` 等关联 ID 索引完备。
- **业务与轨迹隔离**：业务表只存 `session_id` / `run_id` / `user_id` 关联引用，不将高频流式明细塞进核心业务表；调 `app-agent-core` 做好超时、取消与异常透传。

## 前端规范（web-caption-vue）
- **技术栈**：Vue 3 `<script setup>` + TypeScript + Vite + Element Plus（包管理器推荐 `pnpm`）；严禁 `any`、Vue 2 语法与 Options API。
- **独立演进与结构**：前端页面与组件独立开发维护，不与桌面客户端耦合复用组件；API 请求集中 `src/api/*.ts`，复杂弹窗/抽屉按业务视图拆子组件，禁止堆砌单一 View 大文件。

## 调用、鉴权与协议
- **鉴权与透传**：前端只连 `java-caption-server`；后端校验用户登录后，携内部 Token（如 `X-Internal-Token`）与当前用户归属 `user_id`（业务用户表主键）调同机 `127.0.0.1` 的 `app-agent-core`，用 WebClient 透传 SSE 并关闭缓冲与压缩。
- **能力注入**：容量业务能力通过配置化 HTTP Tool 或 MCP 服务暴露给 `app-agent-core`，不向 `app-agent-core` 源码渗透业务代码。

## 存储与迁移细则
- 独占 `caption_db`（MySQL）：维护用户表、权限、容量核心业务与审计记录；严禁直接读写 `agent_core_db`。
- 迁移使用 Flyway：脚本放 `java-caption-server/src/main/resources/db/migration/mysql/`，遵循根文档 `V<正整数版本号>__<小写下划线英文描述>.sql` 命名与只增不改原则；连接账号须具备 DDL 与 `flyway_schema_history` 读写权限；存量库提前规划 baseline 策略。

## 依赖方向
- 单向依赖 `app-agent-core`（HTTP/SSE 协议），禁止反向依赖或引入其 Python 源码。

架构详情见本目录 [ARCHITECTURE.md](ARCHITECTURE.md)。
