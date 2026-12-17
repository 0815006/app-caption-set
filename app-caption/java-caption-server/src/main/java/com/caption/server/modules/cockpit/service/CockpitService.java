package com.caption.server.modules.cockpit.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.analysis.entity.*;
import com.caption.server.modules.analysis.mapper.*;
import com.caption.server.modules.audit.entity.CaptionAuditLog;
import com.caption.server.modules.audit.mapper.CaptionAuditLogMapper;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.forecast.alert.entity.AlertTodo;
import com.caption.server.modules.forecast.alert.service.*;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.service.SystemService;
import java.util.*;
import org.springframework.stereotype.Service;

@Service public class CockpitService {
 private final SystemService systems;private final AnalysisReportMapper reports;private final ReportMetricRowMapper rows;private final CountdownService countdowns;private final AlertEvaluationService alerts;private final CaptionAuditLogMapper audit;private final SysUserMapper users;
 public CockpitService(SystemService s,AnalysisReportMapper r,ReportMetricRowMapper m,CountdownService c,AlertEvaluationService a,CaptionAuditLogMapper l,SysUserMapper u){systems=s;reports=r;rows=m;countdowns=c;alerts=a;audit=l;users=u;}
 public Map<String,Object> overview(UserContext.CurrentUser u){List<ManagedSystem> sys=systems.list(u,null);List<AnalysisReport> rs=reports.selectList(new LambdaQueryWrapper<AnalysisReport>().eq(AnalysisReport::getTenantId,u.tenantId()).orderByDesc(AnalysisReport::getCreateTime));Map<Long,AnalysisReport> latest=new HashMap<>();for(var r:rs)latest.putIfAbsent(r.getSystemId(),r);List<Long> ids=latest.values().stream().map(AnalysisReport::getId).toList();Map<Long,List<ReportMetricRow>> byReport=new HashMap<>();if(!ids.isEmpty())for(var m:rows.selectList(new LambdaQueryWrapper<ReportMetricRow>().in(ReportMetricRow::getReportId,ids).orderByDesc(ReportMetricRow::getSaturationPct)))byReport.computeIfAbsent(m.getReportId(),k->new ArrayList<>()).add(m);List<Map<String,Object>> cards=new ArrayList<>();for(var s:sys){Map<String,Object> c=new LinkedHashMap<>();c.put("id",s.getId());c.put("name",s.getName());c.put("code",s.getCode());c.put("businessLine",s.getBusinessLine());c.put("tier",s.getTier());c.put("healthScore",s.getHealthScore());c.put("status",s.getStatus());c.put("bottleneckSummary",s.getBottleneckSummary());c.put("lastAnalyzedAt",s.getLastAnalyzedAt());List<Map<String,Object>> snaps=new ArrayList<>();AnalysisReport r=latest.get(s.getId());if(r!=null){for(var m:byReport.getOrDefault(r.getId(),List.of()).stream().limit(3).toList()){Map<String,Object> x=new LinkedHashMap<>();x.put("code",m.getCode());x.put("name",m.getName());x.put("extractedValue",m.getExtractedValue());x.put("saturationPct",m.getSaturationPct());x.put("status",m.getStatus());snaps.add(x);}}c.put("snapshotMetrics",snaps);cards.add(c);}return Map.of("systems",cards,"countdowns",countdowns.list(u),"riskTodos",alerts.list(u,"open"));}
 public Map<String,Object> search(UserContext.CurrentUser u,String q){String kw=q==null?"":q.trim();if(kw.isEmpty())return Map.of("systems",List.of(),"reports",List.of());List<ManagedSystem> ss=systems.list(u,kw);List<AnalysisReport> rs=reports.selectList(new LambdaQueryWrapper<AnalysisReport>().eq(AnalysisReport::getTenantId,u.tenantId()).like(AnalysisReport::getTitle,kw).orderByDesc(AnalysisReport::getCreateTime).last("LIMIT 10"));return Map.of("systems",ss.stream().limit(10).toList(),"reports",rs);}
 public List<Map<String,Object>> activities(UserContext.CurrentUser u,int limit){List<Long> ids=users.selectList(new LambdaQueryWrapper<SysUser>().eq(SysUser::getTenantId,u.tenantId())).stream().map(SysUser::getId).toList();if(ids.isEmpty())return List.of();var logs=audit.selectList(new LambdaQueryWrapper<CaptionAuditLog>().in(CaptionAuditLog::getUserId,ids).orderByDesc(CaptionAuditLog::getCreateTime).last("LIMIT "+Math.max(1,Math.min(limit,100))));List<Map<String,Object>> out=new ArrayList<>();for(var l:logs){Map<String,Object> x=new LinkedHashMap<>();x.put("id",l.getId());x.put("time",l.getCreateTime());x.put("userId",l.getUserId());x.put("action",l.getAction());x.put("targetType",l.getTargetType());x.put("targetId",l.getTargetId());x.put("status",l.getResultStatus());x.put("summary",l.getDetailSummary());x.put("reportId","report".equals(l.getTargetType())?l.getTargetId():null);out.add(x);}return out;}
}
