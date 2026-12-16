package com.caption.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 鉴权配置：Token 签名密钥与有效期（密钥仅服务端持有）。 */
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(String tokenSecret, long tokenTtlMs) {
}
