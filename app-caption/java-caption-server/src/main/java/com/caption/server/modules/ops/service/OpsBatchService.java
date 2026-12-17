package com.caption.server.modules.ops.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.*;
import com.caption.server.modules.dictionary.mapper.*;
import com.caption.server.modules.ops.dto.*;
import com.caption.server.modules.ops.entity.*;
import com.caption.server.modules.ops.mapper.*;
import com.caption.server.modules.system.service.SystemService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class OpsBatchService {
 private final OpsBatchMapper mapper;private final OpsFileMapper files;private final SystemService systems;private final AuditService audit;private final BusinessPeriodMapper periods;
 public OpsBatchService(OpsBatchMapper m,OpsFileMapper f,SystemService s,AuditService a,BusinessPeriodMapper p){mapper=m;files=f;systems=s;audit=a;periods=p;}
 public List<OpsBatch> list(UserContext.CurrentUser u,Long systemId){
  LambdaQueryWrapper<OpsBatch> q=new LambdaQueryWrapper<OpsBatch>().eq(OpsBatch::getTenantId,u.tenantId());
  if(systemId!=null){systems.requireOwned(u,systemId);q.eq(OpsBatch::getSystemId,systemId);}
  return mapper.selectList(q.orderByDesc(OpsBatch::getId));
 }
 public OpsBatch requireOwned(UserContext.CurrentUser u,Long id){OpsBatch b=mapper.selectById(id);if(b==null||!u.tenantId().equals(b.getTenantId()))throw BizException.notFound("批次不存在");return b;}
 @Transactional public OpsBatch create(UserContext.CurrentUser u,BatchRequest q){
  if(q.systemId()==null||q.title()==null||q.title().isBlank())throw BizException.badRequest("系统和标题不能为空");systems.requireOwned(u,q.systemId());requireOwnedPeriod(u,q.periodId());
  OpsBatch b=new OpsBatch();b.setTenantId(u.tenantId());b.setSystemId(q.systemId());b.setTitle(q.title());b.setPeriodId(q.periodId());b.setCaptureWindow(nvl(q.captureWindow()));b.setOperatorName(nvl(q.operatorName()));b.setRemark(nvl(q.remark()));b.setCreatedBy(u.userId());mapper.insert(b);
  audit.record(u.userId(),"batch_create","batch",String.valueOf(b.getId()),"","","ok",b.getTitle());return b;
 }
 @Transactional public OpsBatch update(UserContext.CurrentUser u,Long id,BatchRequest q){
  OpsBatch b=requireOwned(u,id);if(q.title()==null||q.title().isBlank())throw BizException.badRequest("标题不能为空");requireOwnedPeriod(u,q.periodId());
  b.setTitle(q.title());b.setPeriodId(q.periodId());b.setCaptureWindow(nvl(q.captureWindow()));b.setOperatorName(nvl(q.operatorName()));b.setRemark(nvl(q.remark()));mapper.updateById(b);return b;
 }
 public BatchFilesView batchFiles(UserContext.CurrentUser u,Long batchId){
  requireOwned(u,batchId);List<OpsFile> rows=files.selectList(new LambdaQueryWrapper<OpsFile>().eq(OpsFile::getBatchId,batchId).eq(OpsFile::getDeleted,false).orderByDesc(OpsFile::getId));
  long archived=rows.stream().filter(f->"archived".equals(f.getStatus())).count();
  return new BatchFilesView(rows.stream().map(OpsFileView::of).toList(),archived,rows.size());
 }
 private void requireOwnedPeriod(UserContext.CurrentUser u,Long id){if(id==null)return;BusinessPeriod p=periods.selectById(id);if(p==null||(p.getTenantId()!=null&&!p.getTenantId().isEmpty()&&!u.tenantId().equals(p.getTenantId())))throw BizException.badRequest("业务时期不存在或无权访问");}
 private String nvl(String s){return s==null?"":s;}
}
