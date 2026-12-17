package com.caption.server.modules.analysis.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.analysis.entity.*;
import com.caption.server.modules.analysis.mapper.*;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.ops.storage.FileStorageService;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.mapper.ManagedSystemMapper;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ArrayNode;
import java.nio.file.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service public class ReportQueryService {
 private final AnalysisReportMapper reports;private final ReportMetricRowMapper rows;private final CapacityLedgerEntryMapper ledger;private final ManagedSystemMapper systems;private final FileStorageService storage;private final ObjectMapper json=new ObjectMapper();
 public ReportQueryService(AnalysisReportMapper r,ReportMetricRowMapper m,CapacityLedgerEntryMapper l,ManagedSystemMapper s,FileStorageService f){reports=r;rows=m;ledger=l;systems=s;storage=f;}
 public List<AnalysisReport> list(UserContext.CurrentUser u,Long systemId,Long periodId,String categoryId,String mode){
  LambdaQueryWrapper<AnalysisReport> q=new LambdaQueryWrapper<AnalysisReport>().eq(AnalysisReport::getTenantId,u.tenantId());
  if(systemId!=null)q.eq(AnalysisReport::getSystemId,systemId);if(periodId!=null)q.eq(AnalysisReport::getPeriodId,periodId);if(categoryId!=null&&!categoryId.isBlank())q.eq(AnalysisReport::getCategoryId,categoryId);if(mode!=null&&!mode.isBlank())q.eq(AnalysisReport::getAnalysisMode,mode);return reports.selectList(q.orderByDesc(AnalysisReport::getId));
 }
 public AnalysisReport requireOwned(UserContext.CurrentUser u,Long id){AnalysisReport r=reports.selectById(id);if(r==null||!u.tenantId().equals(r.getTenantId()))throw BizException.notFound("报告不存在");return r;}
 public Map<String,Object> detail(UserContext.CurrentUser u,Long id){AnalysisReport r=requireOwned(u,id);return Map.of("report",r,"metricRows",rows.selectList(new LambdaQueryWrapper<ReportMetricRow>().eq(ReportMetricRow::getReportId,id).orderByAsc(ReportMetricRow::getSortOrder)));}
 public String export(UserContext.CurrentUser u,Long id){AnalysisReport r=requireOwned(u,id);ManagedSystem s=systems.selectById(r.getSystemId());String code=s==null?"system":s.getCode().replaceAll("[^A-Za-z0-9._-]","_");String rel="reports/"+u.tenantId().replaceAll("[^A-Za-z0-9._-]","_")+"/"+code+"/"+id+".md";try{Path p=storage.resolveSafe(rel);Files.createDirectories(p.getParent());Files.writeString(p,r.getMarkdownReport());return r.getMarkdownReport();}catch(Exception ex){throw new IllegalStateException("导出报告失败",ex);}}
 public Map<String,Object> diff(UserContext.CurrentUser u,Long id,Long otherId){AnalysisReport a=requireOwned(u,id),b=requireOwned(u,otherId);Map<String,ReportMetricRow> bm=new HashMap<>();rows.selectList(new LambdaQueryWrapper<ReportMetricRow>().eq(ReportMetricRow::getReportId,otherId)).forEach(x->bm.put(x.getCode(),x));List<Map<String,Object>> out=new ArrayList<>();
  for(ReportMetricRow x:rows.selectList(new LambdaQueryWrapper<ReportMetricRow>().eq(ReportMetricRow::getReportId,id))){ReportMetricRow y=bm.get(x.getCode());if(y==null)continue;Map<String,Object> d=new LinkedHashMap<>();d.put("code",x.getCode());d.put("name",x.getName());d.put("oldValue",y.getExtractedValue());d.put("newValue",x.getExtractedValue());d.put("oldStatus",y.getStatus());d.put("newStatus",x.getStatus());d.put("saturationDelta",x.getSaturationPct().subtract(y.getSaturationPct()));out.add(d);}
  return Map.of("healthScoreDelta",(a.getHealthScore()==null?0:a.getHealthScore())-(b.getHealthScore()==null?0:b.getHealthScore()),"rows",out);
 }
 public List<CapacityLedgerEntry> trend(UserContext.CurrentUser u,Long systemId,String metricCode,Long from,Long to){LambdaQueryWrapper<CapacityLedgerEntry> q=new LambdaQueryWrapper<CapacityLedgerEntry>().eq(CapacityLedgerEntry::getTenantId,u.tenantId());if(systemId!=null)q.eq(CapacityLedgerEntry::getSystemId,systemId);if(metricCode!=null)q.eq(CapacityLedgerEntry::getMetricCode,metricCode);if(from!=null)q.ge(CapacityLedgerEntry::getRecordedAt,from);if(to!=null)q.le(CapacityLedgerEntry::getRecordedAt,to);return ledger.selectList(q.orderByAsc(CapacityLedgerEntry::getRecordedAt));}
}
