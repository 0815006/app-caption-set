package com.caption.server.modules.dictionary.model.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.dictionary.model.dto.TokenUsageView;
import com.caption.server.modules.dictionary.model.entity.TokenUsageRecord;
import com.caption.server.modules.dictionary.model.mapper.TokenUsageRecordMapper;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class TokenUsageService {
    private final TokenUsageRecordMapper mapper;
    public TokenUsageService(TokenUsageRecordMapper mapper){this.mapper=mapper;}

    public void record(String tenantId, Long systemId, Long reportId, String sessionId, String runId,
            String stage, String modelName, int prompt, int completion, BigDecimal cost, boolean available) {
        TokenUsageRecord r=new TokenUsageRecord();
        r.setTenantId(tenantId);r.setSystemId(systemId);r.setReportId(reportId);r.setSessionId(nvl(sessionId));r.setRunId(nvl(runId));
        r.setStage(nvl(stage));r.setModelName(nvl(modelName));r.setPromptTokens(Math.max(0,prompt));r.setCompletionTokens(Math.max(0,completion));
        r.setTotalTokens(Math.max(0,prompt)+Math.max(0,completion));r.setCostAmount(cost==null?BigDecimal.ZERO:cost);
        r.setRecordedAt(System.currentTimeMillis());r.setUsageAvailable(available);mapper.insert(r);
    }

    public TokenUsageView aggregate(String tenantId, Long from, Long to, Long systemId) {
        LambdaQueryWrapper<TokenUsageRecord> q=new LambdaQueryWrapper<TokenUsageRecord>().eq(TokenUsageRecord::getTenantId,tenantId);
        if(from!=null)q.ge(TokenUsageRecord::getRecordedAt,from); if(to!=null)q.le(TokenUsageRecord::getRecordedAt,to); if(systemId!=null)q.eq(TokenUsageRecord::getSystemId,systemId);
        List<TokenUsageRecord> rows=mapper.selectList(q);
        long prompt=rows.stream().mapToLong(r->r.getPromptTokens()==null?0:r.getPromptTokens()).sum();
        long completion=rows.stream().mapToLong(r->r.getCompletionTokens()==null?0:r.getCompletionTokens()).sum();
        BigDecimal total=rows.stream().map(r->r.getCostAmount()==null?BigDecimal.ZERO:r.getCostAmount()).reduce(BigDecimal.ZERO,BigDecimal::add);
        Map<String,List<TokenUsageRecord>> grouped=new LinkedHashMap<>();
        for(TokenUsageRecord r:rows) grouped.computeIfAbsent((r.getSystemId()==null?"-":r.getSystemId())+"|"+nvl(r.getModelName()),k->new ArrayList<>()).add(r);
        List<TokenUsageView.Item> items=new ArrayList<>();
        grouped.values().forEach(g->{TokenUsageRecord f=g.getFirst();items.add(new TokenUsageView.Item(f.getSystemId(),f.getModelName(),g.stream().mapToLong(r->r.getTotalTokens()==null?0:r.getTotalTokens()).sum(),g.stream().map(r->r.getCostAmount()==null?BigDecimal.ZERO:r.getCostAmount()).reduce(BigDecimal.ZERO,BigDecimal::add)));});
        return new TokenUsageView(prompt,completion,total,rows.stream().allMatch(r->Boolean.TRUE.equals(r.getUsageAvailable())),items);
    }
    private String nvl(String s){return s==null?"":s;}
}
