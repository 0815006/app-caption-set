package com.caption.server.modules.analysis.service;

import com.caption.server.modules.analysis.client.RunOutcome;
import com.caption.server.modules.analysis.entity.*;
import com.caption.server.modules.analysis.mapper.*;
import com.caption.server.modules.analysis.prompt.AnalysisTaskSpec;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.ops.entity.OpsFile;
import com.caption.server.modules.ops.mapper.OpsFileMapper;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.mapper.ManagedSystemMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.regex.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class ReportArchiveService {
 private final AnalysisReportMapper reports;private final ReportMetricRowMapper rows;private final CapacityLedgerEntryMapper ledger;
 private final OpsFileMapper files;private final ManagedSystemMapper systems;private final AuditService audit;
 public ReportArchiveService(AnalysisReportMapper r,ReportMetricRowMapper m,CapacityLedgerEntryMapper l,OpsFileMapper f,ManagedSystemMapper s,AuditService a){reports=r;rows=m;ledger=l;files=f;systems=s;audit=a;}
 @Transactional public long archiveSingleFile(AnalysisTaskSpec spec,JsonNode result,RunOutcome out){
  long now=System.currentTimeMillis();AnalysisReport r=new AnalysisReport();r.setTenantId(spec.getUser().tenantId());r.setSystemId(spec.getSystem().getId());r.setBatchId(spec.getFile().getBatchId());r.setFileId(spec.getFile().getId());r.setPeriodId(spec.getFile().getPeriodId());
  r.setCategoryId(spec.getCategoryName()==null?"":spec.getCategoryName());r.setAnalysisMode(spec.getMode().name());r.setTitle(spec.getSystem().getName()+" - "+spec.getFile().getFileName());r.setIsBaseline(false);
  r.setHealthScore(result.path("healthScore").asInt());r.setStatus(result.path("status").asText());r.setHeadlineSummary(result.path("headlineSummary").asText());r.setTopBottlenecks(result.path("topBottlenecks").toString());r.setMarkdownReport(result.path("markdownReport").asText());
  r.setChunkMeta(result.has("chunkMeta")?result.get("chunkMeta").toString():"");r.setResultJson(result.toString());r.setFileVersion(spec.getFile().getVersion());r.setSessionId(nvl(out.sessionId()));r.setRunId(nvl(out.runId()));r.setCreatedBy(spec.getUser().userId());reports.insert(r);
  JsonNode arr=result.path("extractedMetrics");if(arr.isArray())for(int i=0;i<arr.size();i++){
   JsonNode m=arr.get(i);ReportMetricRow row=new ReportMetricRow();row.setReportId(r.getId());row.setCode(m.path("code").asText());row.setName(m.path("name").asText(m.path("code").asText()));row.setUnit(m.path("unit").asText());row.setExtractedValue(m.path("extractedValue").asText(""));row.setThresholdRule(m.path("thresholdRule").asText(""));row.setSaturationPct(BigDecimal.valueOf(m.path("saturationPct").asDouble(-1)));row.setStatus(m.path("status").asText());row.setEvidenceNote(m.path("evidenceNote").asText(""));row.setSortOrder(m.path("sortOrder").asInt(i));rows.insert(row);
   if(!"missing".equals(row.getStatus())){CapacityLedgerEntry e=new CapacityLedgerEntry();e.setTenantId(r.getTenantId());e.setSystemId(r.getSystemId());e.setPeriodId(r.getPeriodId());e.setMetricCode(row.getCode());e.setMetricName(row.getName());e.setUnit(row.getUnit());e.setNumericValue(extractNumber(row.getExtractedValue()));e.setRawValue(row.getExtractedValue());e.setSaturationPct(row.getSaturationPct());e.setStatus(row.getStatus());e.setReportId(r.getId());e.setFileId(r.getFileId());e.setBatchId(r.getBatchId());e.setEvidenceNote(row.getEvidenceNote());e.setRecordedAt(now);ledger.insert(e);}
  }
  OpsFile f=files.selectById(spec.getFile().getId());if(f!=null){f.setStatus("archived");f.setAnalysisId(r.getId());f.setErrorMsg("");files.updateById(f);}
  ManagedSystem s=systems.selectById(spec.getSystem().getId());if(s!=null){s.setHealthScore(r.getHealthScore());s.setStatus(r.getStatus());s.setBottleneckSummary(r.getHeadlineSummary());s.setLastAnalyzedAt(now);systems.updateById(s);}
  audit.record(spec.getUser().userId(),"analysis_archive","report",String.valueOf(r.getId()),r.getSessionId(),r.getRunId(),"ok",r.getTitle());return r.getId();
 }
 @Transactional public long archiveSummary(AnalysisTaskSpec spec,JsonNode result,RunOutcome out,String categoryId){
  long now=System.currentTimeMillis();AnalysisReport r=new AnalysisReport();r.setTenantId(spec.getUser().tenantId());r.setSystemId(spec.getSystem().getId());r.setPeriodId(spec.getPeriodId());
  r.setCategoryId(categoryId);r.setAnalysisMode(spec.getMode().name());r.setTitle(spec.getSystem().getName()+" - "+categoryId);r.setIsBaseline(false);
  r.setHealthScore(result.has("healthScore")?result.path("healthScore").asInt():result.path("predictedOverallScore").asInt());r.setStatus(result.has("status")?result.path("status").asText():result.path("predictedStatus").asText());
  r.setHeadlineSummary(result.path("headlineSummary").asText(result.path("scalingEfficiencyNote").asText(result.path("predictedStatus").asText())));r.setTopBottlenecks(result.path("topBottlenecks").toString());r.setMarkdownReport(result.path("markdownReport").asText(""));
  r.setResultJson(result.toString());r.setConfidence(result.path("confidence").asText(""));r.setAssumptions(result.path("assumptions").toString());r.setSessionId(nvl(out.sessionId()));r.setRunId(nvl(out.runId()));r.setCreatedBy(spec.getUser().userId());reports.insert(r);
  audit.record(spec.getUser().userId(),"analysis_archive","report",String.valueOf(r.getId()),r.getSessionId(),r.getRunId(),"ok",r.getTitle());return r.getId();
 }
 private BigDecimal extractNumber(String value){if(value==null)return null;Matcher m=Pattern.compile("-?\\d+(?:[.,]\\d+)?").matcher(value.replace(",",""));if(!m.find())return null;try{return new BigDecimal(m.group());}catch(Exception e){return null;}}
 private String nvl(String s){return s==null?"":s;}
}
