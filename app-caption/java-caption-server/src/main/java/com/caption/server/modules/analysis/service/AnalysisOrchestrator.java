package com.caption.server.modules.analysis.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.analysis.client.*;
import com.caption.server.modules.analysis.entity.AnalysisReport;
import com.caption.server.modules.analysis.prompt.*;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.*;
import com.caption.server.modules.dictionary.mapper.*;
import com.caption.server.modules.dictionary.model.service.TokenUsageService;
import com.caption.server.modules.ops.entity.*;
import com.caption.server.modules.ops.mapper.*;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.service.SystemService;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

@Service public class AnalysisOrchestrator {
 private final OpsFileMapper files;private final OpsBatchMapper batches;private final SystemService systems;private final FileCategoryMapper categories;private final BusinessPeriodMapper periods;private final SkillDefinitionMapper skills;private final AgentRunExecutor executor;private final ReportArchiveService archive;private final AnalysisRateLimiter limiter;private final TokenUsageService usage;private final AuditService audit;private final ObjectMapper json=new ObjectMapper();
 private final ConcurrentHashMap<Long,Claim> running=new ConcurrentHashMap<>();
 public AnalysisOrchestrator(OpsFileMapper f,OpsBatchMapper b,SystemService s,FileCategoryMapper c,BusinessPeriodMapper p,SkillDefinitionMapper sk,AgentRunExecutor e,ReportArchiveService a,AnalysisRateLimiter l,TokenUsageService u,AuditService au){files=f;batches=b;systems=s;categories=c;periods=p;skills=sk;executor=e;archive=a;limiter=l;usage=u;audit=au;}
 public Claim claim(long fileId,UserContext.CurrentUser user){
  var lease=limiter.acquire(user.userId());try{
   int n=files.update(null,new UpdateWrapper<OpsFile>().eq("id",fileId).eq("tenant_id",user.tenantId()).eq("deleted",false).in("status","pending","error").set("status","analyzing").set("error_msg",""));
   if(n==0){OpsFile f=files.selectById(fileId);if(f==null||!user.tenantId().equals(f.getTenantId()))throw BizException.notFound("文件不存在");throw BizException.conflict("文件正在分析或状态不允许分析");}
   OpsFile f=files.selectById(fileId);ManagedSystem sys=systems.requireOwned(user,f.getSystemId());OpsBatch batch=batches.selectById(f.getBatchId());
   FileCategory cat=f.getCategoryId()==null?null:visible(categories.selectById(f.getCategoryId()),user.tenantId());BusinessPeriod period=f.getPeriodId()!=null?periods.selectById(f.getPeriodId()):(batch==null?null:periods.selectById(batch.getPeriodId()));
   SkillDefinition skill=cat==null?null:skills.selectById(cat.getBoundSkillId());if(skill!=null&&!skill.getTenantId().isEmpty()&&!user.tenantId().equals(skill.getTenantId()))skill=null;
   AnalysisTaskSpec spec=AnalysisTaskSpec.builder().mode(AnalysisMode.SINGLE_FILE).user(user).system(sys).file(f).categoryName(cat==null?"":cat.getCode()).periodName(period==null?"":period.getName()).periodId(period==null?null:period.getId()).skill(skill).metrics(systems.detail(user,sys.getId()).metrics()).build();
   Claim claim=new Claim(spec,lease,new AtomicBoolean(false));running.put(fileId,claim);return claim;
  }catch(RuntimeException ex){lease.close();throw ex;}
 }
 public RunOutcome execute(Claim claim,AnalysisSseSink sink){
  AnalysisTaskSpec spec=claim.spec();RunOutcome out=null;try{
   AtomicInteger seq=new AtomicInteger(0);AtomicBoolean wroteRunId=new AtomicBoolean(false);AnalysisSseSink wrapped=e->{if(claim.cancelled().get())return;seq.accumulateAndGet((int)e.seqNo(),Math::max);if(!e.runId().isBlank()&&wroteRunId.compareAndSet(false,true))files.update(null,new UpdateWrapper<OpsFile>().eq("id",spec.getFile().getId()).set("current_run_id",e.runId()).set("current_session_id",e.sessionId()));if(sink!=null)sink.onEvent(e);};
   out=executor.execute(spec,wrapped,claim.cancelled()::get);
   if(claim.cancelled().get())return out;
   if(out.success()){
    JsonNode result=json.readTree(out.resultJson());long reportId=archive.archiveSingleFile(spec,result,out);usage.record(spec.getUser().tenantId(),spec.getSystem().getId(),reportId,out.sessionId(),out.runId(),spec.getMode().name(),out.modelName(),out.promptTokens(),out.completionTokens(),java.math.BigDecimal.ZERO,out.usageAvailable());
    if(sink!=null)sink.onEvent(new AgentEvent("done",json.createObjectNode().put("reportId",reportId),seq.incrementAndGet(),out.runId(),out.sessionId(),System.currentTimeMillis()));
   }else{markError(spec.getFile().getId(),out.errorMessage());if(sink!=null){var p=json.createObjectNode();p.put("code",out.errorCode()==null?"UPSTREAM_ERROR":out.errorCode());p.put("message",out.errorMessage()==null?"分析失败":out.errorMessage());p.put("retryable",true);sink.onEvent(new AgentEvent("error",p,seq.incrementAndGet(),out.runId(),out.sessionId(),System.currentTimeMillis()));}}
   return out;
  }catch(Exception ex){if(!claim.cancelled().get())markError(spec.getFile().getId(),ex.getMessage());if(out==null)out=new RunOutcome(false,null,"","","UPSTREAM_ERROR",ex.getMessage(),false,0,0,"");return out;}
  finally{running.remove(spec.getFile().getId(),claim);claim.lease().close();}
 }
 public void cancel(UserContext.CurrentUser user,String runId){
  OpsFile f=files.selectOne(new LambdaQueryWrapper<OpsFile>().eq(OpsFile::getCurrentRunId,runId).eq(OpsFile::getTenantId,user.tenantId()).eq(OpsFile::getDeleted,false));if(f==null)throw BizException.notFound("运行不存在");
  Claim claim=running.get(f.getId());if(claim!=null)claim.cancelled().set(true);
  try{executor.cancel(user,runId);}catch(Exception ignore){}
  files.update(null,new UpdateWrapper<OpsFile>().eq("id",f.getId()).eq("current_run_id",runId).eq("status","analyzing").set("status","pending").set("current_run_id",null).set("current_session_id",null).set("error_msg",""));audit.record(user.userId(),"analysis_cancel","file",String.valueOf(f.getId()),f.getCurrentSessionId(),runId,"ok","");
 }
 public Map<String,Object> status(UserContext.CurrentUser user,long fileId){OpsFile f=files.selectById(fileId);if(f==null||!user.tenantId().equals(f.getTenantId())||Boolean.TRUE.equals(f.getDeleted()))throw BizException.notFound("文件不存在");Map<String,Object> m=new LinkedHashMap<>();m.put("status",f.getStatus());m.put("runId",f.getCurrentRunId());m.put("sessionId",f.getCurrentSessionId());m.put("analysisId",f.getAnalysisId());m.put("errorMsg",f.getErrorMsg());return m;}
 private void markError(long fileId,String msg){files.update(null,new UpdateWrapper<OpsFile>().eq("id",fileId).eq("status","analyzing").set("status","error").set("error_msg",msg==null?"分析失败":msg.substring(0,Math.min(msg.length(),900))));}
 private <T> T visible(T row,String tenant){if(row instanceof FileCategory c){if(!c.getTenantId().isEmpty()&&!tenant.equals(c.getTenantId()))return null;}return row;}
 public record Claim(AnalysisTaskSpec spec,AnalysisRateLimiter.Lease lease,AtomicBoolean cancelled){}
}
