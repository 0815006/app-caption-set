# app-caption 顶层架构设计

> AI 容量指挥官 Web 应用工程（前端 + 后端子模块）。本文档为基线架构设计，公共契约与迁移通则见根 [AGENTS.md](../AGENTS.md)。

## 子模块

| 子模块 | 技术栈 | 职责 |
| --- | --- | --- |
| `web-caption-vue` | Vue 3 + TypeScript + Vite + Element Plus | 独立 Web UI：会话交互、SSE 流式渲染、任务中止、人工确认界面；只走业务后端入口 |
| `java-caption-server` | Java 21 + Spring Boot + MyBatis Plus + Flyway | 用户与权限管理、容量业务持久化、限流/熔断、审计；鉴权后携内部 Token 与 `user_id` 透传 `app-agent-core` SSE 流 |

## 调用链路

```text
浏览器 (web-caption-vue)
  --HTTPS / SSE-->
java-caption-server (校验登录态 + 注入内部 Token 与 user_id)
  --127.0.0.1 HTTP / SSE-->
app-agent-core (server 模式) --> 模型 / 配置化业务工具 (HTTP Tool / MCP)
```

## 引用关系与边界

- **协议调用**：仅通过 HTTP/SSE 调用 `app-agent-core`（`server` 模式），不引入其 Python 源码。
- **业务与用户归属**：本工程拥有业务用户表与完整容量业务逻辑；通过 `user_id` 与内部 Token 向 `app-agent-core` 传递用户归属用于会话归属及沙箱隔离。
- **独立前端**：`web-caption-vue` 独立演进，不承担跨工程给客户端共享组件包的职责。
- **安全边界**：模型 Key 与内部 Token 仅留服务端配置，严禁下发前端；`app-agent-core` 不暴露公网。

## 存储设计

- 独占 `caption_db`（MySQL）：用户表、权限、容量业务表与审计记录；时间字段统一 **UTC 毫秒时间戳（`BIGINT`）**，审计字段统一 `create_time` / `update_time`。
- 与 `agent_core_db` 物理/逻辑隔离，跨库仅通过 `session_id` / `run_id` / `user_id` 逻辑关联，不做跨库外键或直连对方表。

## 演进顺序

1. 打通最小链路：用户登录 → 发起会话 → 透传 `user_id` 与 SSE 流式展示 → 取消/超时/断线恢复。
2. 补齐业务会话关联持久化、审计记录与用户并发限流。
3. 以配置化工具/MCP 方式接入容量业务工具（指标分析、离线容量文本解析）。
