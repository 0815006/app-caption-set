package com.caption.server.modules.sessionref.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.sessionref.entity.CaptionSessionRef;
import com.caption.server.modules.sessionref.mapper.CaptionSessionRefMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/** 会话引用服务：登记/查询当前用户的会话引用。 */
@Service
public class SessionRefService {

    private final CaptionSessionRefMapper mapper;

    public SessionRefService(CaptionSessionRefMapper mapper) {
        this.mapper = mapper;
    }

    public void register(String sessionId, long userId, String tenantId, String title) {
        CaptionSessionRef existing = mapper.selectOne(
                new LambdaQueryWrapper<CaptionSessionRef>()
                        .eq(CaptionSessionRef::getSessionId, sessionId));
        if (existing != null) {
            return;
        }
        CaptionSessionRef ref = new CaptionSessionRef();
        ref.setSessionId(sessionId);
        ref.setUserId(userId);
        ref.setTenantId(tenantId);
        ref.setTitle(title == null ? "" : title);
        ref.setLastRunId("");
        mapper.insert(ref);
    }

    public List<CaptionSessionRef> listByUser(long userId) {
        return mapper.selectList(new LambdaQueryWrapper<CaptionSessionRef>()
                .eq(CaptionSessionRef::getUserId, userId)
                .orderByDesc(CaptionSessionRef::getUpdateTime));
    }

    public void updateLastRun(String sessionId, String runId) {
        CaptionSessionRef existing = mapper.selectOne(
                new LambdaQueryWrapper<CaptionSessionRef>()
                        .eq(CaptionSessionRef::getSessionId, sessionId));
        if (existing != null) {
            existing.setLastRunId(runId);
            mapper.updateById(existing);
        }
    }
}
