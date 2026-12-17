package com.caption.server.modules.forecast.forecast.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.analysis.client.RunOutcome;
import com.caption.server.modules.analysis.entity.AnalysisReport;
import com.caption.server.modules.analysis.mapper.AnalysisReportMapper;
import com.caption.server.modules.analysis.prompt.*;
import com.caption.server.modules.analysis.service.*;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.baseline.entity.PeriodBaseline;
import com.caption.server.modules.baseline.mapper.PeriodBaselineMapper;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.dictionary.model.service.CaptionSettingService;
import com.caption.server.modules.forecast.alert.entity.SpecialEventCountdown;
import com.caption.server.modules.forecast.alert.mapper.SpecialEventCountdownMapper;
import com.caption.server.modules.forecast.forecast.dto.ForecastRequest;
import com.caption.server.modules.forecast.forecast.entity.ForecastRun;
import com.caption.server.modules.forecast.forecast.mapper.ForecastRunMapper;
import com.caption.server.modules.system.service.SystemService;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class ForecastOrchestrator {
    private final SystemService systems;
    private final PeriodBaselineMapper baselines;
    private final AnalysisReportMapper reports;
    private final SkillDefinitionMapper skills;
    private final CaptionSettingService settings;
    private final SpecialEventCountdownMapper countdowns;
    private final AgentRunExecutor executor;
    private final ReportArchiveService archive;
    private final ForecastRunMapper runs;
    private final ObjectMapper json = new ObjectMapper();

    public ForecastOrchestrator(SystemService s, PeriodBaselineMapper b, AnalysisReportMapper r,
            SkillDefinitionMapper k, CaptionSettingService st, SpecialEventCountdownMapper c,
            AgentRunExecutor e, ReportArchiveService a, ForecastRunMapper fr) {
        systems=s; baselines=b; reports=r; skills=k; settings=st; countdowns=c;
        executor=e; archive=a; runs=fr;
    }

    public ForecastRun run(UserContext.CurrentUser u, ForecastRequest req, AnalysisSseSink sink) {
        if (req.growthMode()==null) throw BizException.badRequest("增长模式不能为空");
        if ("TARGET_TPS".equals(req.growthMode()) && (req.targetTps()==null || req.targetTps().signum()<=0))
            throw BizException.badRequest("目标 TPS 必须大于0");
        if (!"TARGET_TPS".equals(req.growthMode()) && (req.growthValue()==null || req.growthValue().signum()<=0))
            throw BizException.badRequest("增长值必须大于0");
        var sys=systems.requireOwned(u,req.systemId());
        PeriodBaseline b=baselines.selectOne(new LambdaQueryWrapper<PeriodBaseline>()
                .eq(PeriodBaseline::getTenantId,u.tenantId()).eq(PeriodBaseline::getSystemId,sys.getId())
                .eq(PeriodBaseline::getPeriodId,req.baselinePeriodId())
                .eq(PeriodBaseline::getIsCurrent,true).last("LIMIT 1"));
        if (b==null) throw BizException.badRequest("基线不存在或非当前基线");
        AnalysisReport br=reports.selectById(b.getReportId());
        BigDecimal floatPct=req.scenarioFloatPct()==null
                ? new BigDecimal(settings.get(u).getOrDefault("forecast.scenario_float_pct","20"))
                : req.scenarioFloatPct();
        StringBuilder ctx=new StringBuilder("基准时期：").append(b.getPeriodName())
                .append("；基准指标：").append(b.getKeyNote()).append("；事件：").append(req.eventName())
                .append("；增长模式：").append(req.growthMode()).append("；目标TPS：").append(req.targetTps())
                .append("；增长值：").append(req.growthValue()).append("；架构变更：").append(req.architectureChange())
                .append("；三情景浮动：").append(floatPct).append("%；乐观倍率=目标×(1-f)，悲观=目标×(1+f)。\n");
        SkillDefinition sk=skills.selectOne(new LambdaQueryWrapper<SkillDefinition>()
                .eq(SkillDefinition::getCode,"SKILL_CAPACITY_FORECAST")
                .in(SkillDefinition::getTenantId,"",u.tenantId()).last("LIMIT 1"));
        var spec=AnalysisTaskSpec.builder().mode(AnalysisMode.CAPACITY_FORECAST).user(u).system(sys)
                .periodId(req.baselinePeriodId()).periodName(b.getPeriodName()).skill(sk)
                .metrics(systems.detail(u,sys.getId()).metrics()).extraContext(ctx.toString()).build();
        RunOutcome out=executor.execute(spec,sink);
        if (!out.success()) throw BizException.upstream(out.errorMessage());
        ObjectNode result=(ObjectNode)parse(out.resultJson());
        String confReason="";
        long staleDays=Long.parseLong(settings.get(u).getOrDefault("forecast.baseline_stale_days","30"));
        if (br==null || br.getCreateTime()==null || br.getCreateTime()<System.currentTimeMillis()-staleDays*86400000L) {
            result.put("confidence","low"); confReason="基线缺失/陈旧"; result.put("confidenceReason",confReason);
        }
        long reportId=archive.archiveSummary(spec,result,out,"CAPACITY_FORECAST");
        String baselineSat="";
        if (result.path("scenarios").isArray()) for (JsonNode sc:result.path("scenarios"))
            if ("baseline".equals(sc.path("key").asText())) baselineSat=sc.path("peakSaturationPct").asText("");
        SpecialEventCountdown cd=null;
        if (req.countdownId()!=null) cd=countdowns.selectById(req.countdownId());
        else if (req.eventName()!=null) cd=countdowns.selectOne(new LambdaQueryWrapper<SpecialEventCountdown>()
                .eq(SpecialEventCountdown::getTenantId,u.tenantId()).eq(SpecialEventCountdown::getSystemId,sys.getId())
                .eq(SpecialEventCountdown::getEventName,req.eventName()).last("LIMIT 1"));
        if (cd!=null) {
            cd.setPredictedSaturationPct(baselineSat.isBlank()?null:new BigDecimal(baselineSat));
            cd.setStatus(result.path("predictedStatus").asText()); cd.setHasPlaybook(true); countdowns.updateById(cd);
        }
        ForecastRun r=new ForecastRun();
        r.setTenantId(u.tenantId());r.setSystemId(sys.getId());r.setReportId(reportId);
        r.setBaselinePeriodId(req.baselinePeriodId());r.setCountdownId(cd==null?req.countdownId():cd.getId());
        r.setEventName(req.eventName());r.setGrowthMode(req.growthMode());
        r.setGrowthValue(req.growthValue()==null?BigDecimal.ZERO:req.growthValue());
        r.setTargetTps(req.targetTps());r.setTargetConcurrency(req.targetConcurrency());
        r.setArchitectureChange(req.architectureChange());r.setScenarioFloatPct(floatPct);
        r.setResultJson(result.toString());r.setConfidence(result.path("confidence").asText());
        r.setConfidenceReason(confReason);r.setAssumptions(result.path("assumptions").toString());
        r.setStatus("success");r.setSessionId(out.sessionId());r.setRunId(out.runId());r.setCreatedBy(u.userId());
        runs.insert(r);
        return r;
    }

    private JsonNode parse(String value) {
        try { return json.readTree(value); }
        catch (Exception ex) { throw BizException.upstream("推演结果解析失败"); }
    }
}
