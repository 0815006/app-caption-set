package com.caption.server.modules.audit.service;

import com.caption.server.modules.audit.entity.CaptionAuditLog;
import com.caption.server.modules.audit.mapper.CaptionAuditLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** 审计写入：失败不阻断主流程，仅告警日志。 */
@Slf4j
@Service
public class AuditService {

    private static final int MAX_SUMMARY_CHARS = 1000;
    private final CaptionAuditLogMapper mapper;

    public AuditService(CaptionAuditLogMapper mapper) {
        this.mapper = mapper;
    }

    public void record(long userId, String action, String targetType, String targetId,
            String sessionId, String runId, String resultStatus, String detailSummary) {
        try {
            CaptionAuditLog entry = new CaptionAuditLog();
            entry.setUserId(userId);
            entry.setAction(action);
            entry.setTargetType(targetType == null ? "" : targetType);
            entry.setTargetId(targetId == null ? "" : targetId);
            entry.setSessionId(sessionId == null ? "" : sessionId);
            entry.setRunId(runId == null ? "" : runId);
            entry.setResultStatus(resultStatus == null ? "" : resultStatus);
            String summary = detailSummary == null ? "" : detailSummary;
            entry.setDetailSummary(summary.length() > MAX_SUMMARY_CHARS
                    ? summary.substring(0, MAX_SUMMARY_CHARS) : summary);
            mapper.insert(entry);
        } catch (Exception ex) {
            log.warn("审计写入失败 action={} userId={}: {}", action, userId, ex.getMessage());
        }
    }
}
