package com.caption.server.modules.forecast.compare.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.api.ErrorCode;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.analysis.client.RunOutcome;
import com.caption.server.modules.analysis.prompt.*;
import com.caption.server.modules.analysis.service.*;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.baseline.entity.PeriodBaseline;
import com.caption.server.modules.baseline.mapper.PeriodBaselineMapper;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.forecast.compare.dto.CompareRequest;
import com.caption.server.modules.forecast.compare.entity.CompareRun;
import com.caption.server.modules.forecast.compare.mapper.CompareRunMapper;
import com.caption.server.modules.system.service.SystemService;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class CompareOrchestrator {
    private final SystemService systems;
    private final PeriodBaselineMapper baselines;
    private final SkillDefinitionMapper skills;
    private final AgentRunExecutor executor;
    private final ReportArchiveService archive;
    private final CompareRunMapper runs;
    private final ObjectMapper json = new ObjectMapper();

    public CompareOrchestrator(SystemService s, PeriodBaselineMapper b, SkillDefinitionMapper k,
            AgentRunExecutor e, ReportArchiveService a, CompareRunMapper r) {
        systems=s; baselines=b; skills=k; executor=e; archive=a; runs=r;
    }

    public CompareRun run(UserContext.CurrentUser u, CompareRequest req, AnalysisSseSink sink) {
        if (req.periodIds()==null || req.periodIds().size()<2 || req.periodIds().size()>4)
            throw BizException.badRequest("对比时期必须为2~4个");
        var sys=systems.requireOwned(u,req.systemId());
        List<PeriodBaseline> bs=baselines.selectList(new LambdaQueryWrapper<PeriodBaseline>()
                .eq(PeriodBaseline::getTenantId,u.tenantId()).eq(PeriodBaseline::getSystemId,sys.getId())
                .eq(PeriodBaseline::getIsCurrent,true).in(PeriodBaseline::getPeriodId,req.periodIds()));
        if (bs.size()!=new HashSet<>(req.periodIds()).size())
            throw new BizException(ErrorCode.BAD_REQUEST,"BASELINE_MISSING",400);
        StringBuilder ctx=new StringBuilder();
        for (PeriodBaseline b:bs) ctx.append("时期 ").append(b.getPeriodName()).append("：peakTps=")
                .append(b.getPeakTps()).append(", cpu=").append(b.getCpuPct()).append(", mem=")
                .append(b.getMemPct()).append(", aac=").append(b.getDbActiveSessions()).append("\n");
        SkillDefinition sk=skills.selectOne(new LambdaQueryWrapper<SkillDefinition>()
                .eq(SkillDefinition::getCode,"SKILL_MULTI_PERIOD_COMPARE")
                .in(SkillDefinition::getTenantId,"",u.tenantId()).last("LIMIT 1"));
        var spec=AnalysisTaskSpec.builder().mode(AnalysisMode.MULTI_PERIOD_COMPARE).user(u).system(sys)
                .periodName(req.periodIds().toString()).skill(sk)
                .metrics(systems.detail(u,sys.getId()).metrics()).extraContext(ctx.toString()).build();
        RunOutcome out=executor.execute(spec,sink);
        if (!out.success()) throw BizException.upstream(out.errorMessage());
        JsonNode result=parse(out.resultJson());
        long reportId=archive.archiveSummary(spec,result,out,"PERIOD_COMPARE");
        CompareRun r=new CompareRun();
        r.setTenantId(u.tenantId());r.setSystemId(sys.getId());r.setReportId(reportId);
        r.setPeriodIds(req.periodIds().toString());r.setResultJson(result.toString());
        r.setMarkdownReport(result.path("markdownReport").asText());r.setStatus("success");
        r.setSessionId(out.sessionId());r.setRunId(out.runId());r.setCreatedBy(u.userId());
        runs.insert(r);
        return r;
    }

    private JsonNode parse(String value) {
        try { return json.readTree(value); }
        catch (Exception ex) { throw BizException.upstream("对比结果解析失败"); }
    }
}
