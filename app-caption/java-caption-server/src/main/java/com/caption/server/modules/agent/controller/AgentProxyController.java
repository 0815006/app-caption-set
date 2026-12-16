package com.caption.server.modules.agent.controller;

import com.caption.server.modules.agent.service.AgentProxyService;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.sessionref.service.SessionRefService;
import java.util.Map;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import reactor.core.publisher.Flux;

/** 智能体透传代理路由：鉴权后转发，SSE 响应关闭一切缓冲。 */
@RestController
@RequestMapping("/api/agent")
public class AgentProxyController {

    private final AgentProxyService proxyService;
    private final SessionRefService sessionRefService;
    private final AuditService auditService;

    public AgentProxyController(AgentProxyService proxyService,
            SessionRefService sessionRefService, AuditService auditService) {
        this.proxyService = proxyService;
        this.sessionRefService = sessionRefService;
        this.auditService = auditService;
    }

    @PostMapping("/sessions")
    public ResponseEntity<String> createSession(@RequestBody(required = false) String body) {
        UserContext.CurrentUser user = UserContext.require();
        String response = proxyService.postJson("/api/v1/sessions", body, user).block();
        String sessionId = proxyService.extractSessionId(response);
        if (sessionId != null) {
            sessionRefService.register(sessionId, user.userId(), user.tenantId(), "");
            auditService.record(user.userId(), "session_create", "session", sessionId,
                    sessionId, "", "ok", "");
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @GetMapping("/sessions")
    public ResponseEntity<Object> listSessions() {
        UserContext.CurrentUser user = UserContext.require();
        return ResponseEntity.ok(Map.of("code", 0, "data",
                sessionRefService.listByUser(user.userId())));
    }

    @PostMapping(value = "/runs/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> streamRun(@RequestBody String body) {
        UserContext.CurrentUser user = UserContext.require();
        auditService.record(user.userId(), "run_stream", "run", "", "", "", "started", "");
        return sseResponse(proxyService.postSse("/api/v1/runs/stream", body, user));
    }

    @PostMapping("/runs/{runId}/cancel")
    public ResponseEntity<String> cancelRun(@PathVariable String runId) {
        UserContext.CurrentUser user = UserContext.require();
        String response = proxyService
                .postJson("/api/v1/runs/" + runId + "/cancel", "{}", user).block();
        auditService.record(user.userId(), "run_cancel", "run", runId, "", runId, "ok", "");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @PostMapping(value = "/runs/{runId}/approval", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<StreamingResponseBody> submitApproval(
            @PathVariable String runId, @RequestBody String body) {
        UserContext.CurrentUser user = UserContext.require();
        auditService.record(user.userId(), "run_approval", "run", runId, "", runId, "submitted",
                body);
        return sseResponse(proxyService.postSse("/api/v1/runs/" + runId + "/approval", body, user));
    }

    @GetMapping("/runs/{runId}/resume")
    public ResponseEntity<String> resumeRun(
            @PathVariable String runId,
            @RequestParam(defaultValue = "0") long afterSeqNo) {
        UserContext.CurrentUser user = UserContext.require();
        String response = proxyService
                .getJson("/api/v1/runs/" + runId + "/resume?after_seq_no=" + afterSeqNo, user)
                .block();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    /** 零缓冲逐块写出：每个 DataBuffer 立即 flush；浏览器断开时写失败联动取消上游。 */
    private ResponseEntity<StreamingResponseBody> sseResponse(Flux<DataBuffer> flux) {
        StreamingResponseBody stream = outputStream -> flux
                .doOnNext(buffer -> {
                    try {
                        byte[] bytes = new byte[buffer.readableByteCount()];
                        buffer.read(bytes);
                        outputStream.write(bytes);
                        outputStream.flush();
                    } catch (java.io.IOException ex) {
                        throw new RuntimeException("下游连接已断开", ex);
                    } finally {
                        DataBufferUtils.release(buffer);
                    }
                })
                .blockLast();
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .header("Cache-Control", "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(stream);
    }
}
