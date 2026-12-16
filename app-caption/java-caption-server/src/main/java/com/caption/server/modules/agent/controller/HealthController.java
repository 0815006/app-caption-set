package com.caption.server.modules.agent.controller;

import com.caption.server.common.api.Result;
import com.caption.server.modules.agent.service.AgentProxyService;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 健康检查：汇总后端状态与 app-agent-core 探活结果（公开端点）。 */
@RestController
public class HealthController {

    private final AgentProxyService proxyService;

    public HealthController(AgentProxyService proxyService) {
        this.proxyService = proxyService;
    }

    @GetMapping("/api/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("server", "ok");
        try {
            String core = proxyService.coreHealth().block(Duration.ofSeconds(3));
            data.put("agentCore", core);
        } catch (Exception ex) {
            data.put("agentCore", "unreachable");
        }
        return Result.ok(data);
    }
}
