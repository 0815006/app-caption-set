package com.caption.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** app-agent-core 连接配置：仅回环地址，内部 Token 只留服务端。 */
@ConfigurationProperties(prefix = "agent-core")
public record AgentCoreProperties(
        String baseUrl,
        String internalToken,
        int connectTimeoutMs,
        long readTimeoutMs) {
}
