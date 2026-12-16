package com.caption.server.modules.agent.service;

import com.caption.server.common.exception.BizException;
import com.caption.server.config.AgentCoreProperties;
import com.caption.server.modules.auth.UserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.function.Consumer;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * app-agent-core 受控代理：强制注入内部 Token 与登录用户归属，
 * 禁止采信前端传入的 X-User-Id；SSE 零缓冲逐块透传。
 */
@Service
public class AgentProxyService {

    private final WebClient webClient;
    private final AgentCoreProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AgentProxyService(WebClient agentCoreWebClient, AgentCoreProperties properties) {
        this.webClient = agentCoreWebClient;
        this.properties = properties;
    }

    private Consumer<HttpHeaders> authHeaders(UserContext.CurrentUser user) {
        return headers -> {
            headers.set("X-Internal-Token", properties.internalToken());
            headers.set("X-User-Id", String.valueOf(user.userId()));
            headers.set("X-Tenant-Id", user.tenantId());
        };
    }

    /** JSON 请求透传（sessions/cancel/resume 等），原样返回上游响应体。 */
    public Mono<String> postJson(String path, String bodyJson, UserContext.CurrentUser user) {
        return webClient.post().uri(path)
                .headers(authHeaders(user))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(bodyJson == null ? "{}" : bodyJson)
                .retrieve()
                .bodyToMono(String.class)
                .onErrorMap(WebClientResponseException.class, this::mapUpstreamError);
    }

    public Mono<String> getJson(String path, UserContext.CurrentUser user) {
        return webClient.get().uri(path)
                .headers(authHeaders(user))
                .retrieve()
                .bodyToMono(String.class)
                .onErrorMap(WebClientResponseException.class, this::mapUpstreamError);
    }

    /** SSE 零缓冲透传：DataBuffer 原样转发，浏览器断开时 Reactor 自动取消上游订阅。 */
    public Flux<DataBuffer> postSse(String path, String bodyJson, UserContext.CurrentUser user) {
        return webClient.post().uri(path)
                .headers(authHeaders(user))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(bodyJson == null ? "{}" : bodyJson)
                .retrieve()
                .bodyToFlux(DataBuffer.class)
                .onErrorMap(WebClientResponseException.class, this::mapUpstreamError);
    }

    /** 探活上游 /health（公开端点，无需内部 Token）。 */
    public Mono<String> coreHealth() {
        return webClient.get().uri("/health").retrieve().bodyToMono(String.class);
    }

    public String extractSessionId(String responseJson) {
        try {
            JsonNode node = objectMapper.readTree(responseJson);
            JsonNode sessionId = node.get("session_id");
            return sessionId == null ? null : sessionId.asText();
        } catch (Exception ex) {
            return null;
        }
    }

    private BizException mapUpstreamError(WebClientResponseException ex) {
        return new BizException(
                com.caption.server.common.api.ErrorCode.UPSTREAM_ERROR,
                "智能体核心返回异常: HTTP " + ex.getStatusCode().value(),
                ex.getStatusCode().value() >= 500 ? 502 : ex.getStatusCode().value());
    }
}
