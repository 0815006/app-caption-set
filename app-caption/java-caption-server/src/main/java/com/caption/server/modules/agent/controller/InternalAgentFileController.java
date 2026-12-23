package com.caption.server.modules.agent.controller;

import com.caption.server.config.AgentCoreProperties;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.ops.dto.AgentFileContentView;
import com.caption.server.modules.ops.service.OpsFileService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 仅供 app-agent-core 调用的内部文件正文接口，不接受浏览器登录态。 */
@RestController
@RequestMapping("/internal/agent/files")
public class InternalAgentFileController {
    private final AgentCoreProperties properties;
    private final OpsFileService files;

    public InternalAgentFileController(AgentCoreProperties properties, OpsFileService files) {
        this.properties = properties;
        this.files = files;
    }

    @GetMapping("/content")
    public ResponseEntity<AgentFileContentView> content(
            @RequestHeader(value = "X-Internal-Token", required = false) String token,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-Tenant-Id", required = false) String tenantId,
            @RequestParam("file_id") long fileId,
            @RequestParam(required = false) Integer offset,
            @RequestParam(required = false) Integer limit) {
        if (!tokenMatches(token)) {
            throw BizException.unauthorized("内部 Token 缺失或不正确");
        }
        if (userId == null || userId.isBlank() || tenantId == null || tenantId.isBlank()) {
            throw BizException.forbidden("缺少用户或租户归属");
        }
        long parsedUserId;
        try {
            parsedUserId = Long.parseLong(userId);
        } catch (NumberFormatException ex) {
            throw BizException.forbidden("用户归属格式不正确");
        }
        return ResponseEntity.ok(files.agentContent(parsedUserId, tenantId, fileId, offset, limit));
    }

    private boolean tokenMatches(String provided) {
        String expected = properties.internalToken();
        if (provided == null || expected == null || expected.isBlank()) return false;
        return MessageDigest.isEqual(
                provided.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }
}
