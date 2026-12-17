package com.caption.server.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.mapper.MetricDefinitionMapper;
import com.caption.server.modules.system.dto.*;
import com.caption.server.modules.system.entity.*;
import com.caption.server.modules.system.mapper.*;
import java.util.*;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service public class SystemService {
 private final ManagedSystemMapper mapper; private final SystemMetricBindingMapper bindings; private final MetricDefinitionMapper metrics;
 private final AuditService audit; private final JdbcTemplate jdbc;
 public SystemService(ManagedSystemMapper m,SystemMetricBindingMapper b,MetricDefinitionMapper md,AuditService a,JdbcTemplate j){
  mapper=m;bindings=b;metrics=md;audit=a;jdbc=j;
 }
 public List<ManagedSystem> list(UserContext.CurrentUser u,String keyword){
  LambdaQueryWrapper<ManagedSystem> q=new LambdaQueryWrapper<ManagedSystem>().eq(ManagedSystem::getTenantId,u.tenantId());
  if(keyword!=null&&!keyword.isBlank())q.and(w->w.like(ManagedSystem::getName,keyword).or().like(ManagedSystem::getCode,keyword));
  return mapper.selectList(q.orderByDesc(ManagedSystem::getHealthScore).orderByDesc(ManagedSystem::getLastAnalyzedAt));
 }
 public ManagedSystem requireOwned(UserContext.CurrentUser u,Long id){
  ManagedSystem s=mapper.selectById(id); if(s==null||!u.tenantId().equals(s.getTenantId()))throw BizException.notFound("系统不存在"); return s;
 }
 public SystemView detail(UserContext.CurrentUser u,Long id){ManagedSystem s=requireOwned(u,id);return new SystemView(s,mergedMetrics(u,s));}
 @Transactional public SystemView create(UserContext.CurrentUser u,SystemRequest q){
  validate(q); if(mapper.selectCount(new LambdaQueryWrapper<ManagedSystem>().eq(ManagedSystem::getTenantId,u.tenantId()).eq(ManagedSystem::getCode,q.code()))>0)throw BizException.conflict("系统编码已存在");
  ManagedSystem s=new ManagedSystem();s.setTenantId(u.tenantId());s.setCreatedBy(u.userId());apply(s,q);s.setHealthScore(0);s.setStatus("healthy");s.setBottleneckSummary("");mapper.insert(s);
  audit.record(u.userId(),"system_create","system",String.valueOf(s.getId()),"","","ok",s.getName());return detail(u,s.getId());
 }
 @Transactional public SystemView update(UserContext.CurrentUser u,Long id,SystemRequest q){
  validate(q);ManagedSystem s=requireOwned(u,id);
  if(mapper.selectCount(new LambdaQueryWrapper<ManagedSystem>().eq(ManagedSystem::getTenantId,u.tenantId()).eq(ManagedSystem::getCode,q.code()).ne(ManagedSystem::getId,id))>0)throw BizException.conflict("系统编码已存在");
  apply(s,q);mapper.updateById(s);audit.record(u.userId(),"system_update","system",String.valueOf(id),"","","ok",s.getName());return detail(u,id);
 }
 @Transactional public void delete(UserContext.CurrentUser u,Long id){
  ManagedSystem s=requireOwned(u,id); if(count("ops_file","system_id",id)>0||count("analysis_report","system_id",id)>0)throw BizException.conflict("系统已有文件或报告，不能删除");
  bindings.delete(new LambdaQueryWrapper<SystemMetricBinding>().eq(SystemMetricBinding::getSystemId,id));mapper.deleteById(id);
  audit.record(u.userId(),"system_delete","system",String.valueOf(id),"","","ok",s.getName());
 }
 @Transactional public SystemView bindMetrics(UserContext.CurrentUser u,Long id,MetricBindingRequest req){
  ManagedSystem s=requireOwned(u,id); List<Long> ids=req.customMetricIds()==null?List.of():req.customMetricIds().stream().distinct().toList();
  for(Long mid:ids){MetricDefinition m=metrics.selectById(mid);if(m==null||!(m.getTenantId().isEmpty()||u.tenantId().equals(m.getTenantId()))||Boolean.TRUE.equals(m.getIsMandatory()))throw BizException.badRequest("无效的定制指标: "+mid);}
  bindings.delete(new LambdaQueryWrapper<SystemMetricBinding>().eq(SystemMetricBinding::getSystemId,id));
  for(Long mid:ids){SystemMetricBinding b=new SystemMetricBinding();b.setSystemId(id);b.setMetricId(mid);b.setTenantId(u.tenantId());bindings.insert(b);}
  return detail(u,id);
 }
 private List<MetricDefinition> mergedMetrics(UserContext.CurrentUser u,ManagedSystem s){
  Set<Long> custom=bindings.selectList(new LambdaQueryWrapper<SystemMetricBinding>().eq(SystemMetricBinding::getSystemId,s.getId())).stream().map(SystemMetricBinding::getMetricId).collect(java.util.stream.Collectors.toSet());
  List<MetricDefinition> rows=metrics.selectList(new LambdaQueryWrapper<MetricDefinition>().in(MetricDefinition::getTenantId,"",u.tenantId()).orderByAsc(MetricDefinition::getSortOrder).orderByAsc(MetricDefinition::getId));
  Map<String,MetricDefinition> dedup=new LinkedHashMap<>();
  for(MetricDefinition m:rows)if(u.tenantId().equals(m.getTenantId()))dedup.put(m.getCode(),m);
  for(MetricDefinition m:rows)dedup.putIfAbsent(m.getCode(),m);
  return dedup.values().stream().filter(m->Boolean.TRUE.equals(m.getIsMandatory())||custom.contains(m.getId())).toList();
 }
 private long count(String table,String column,long id){try{Long n=jdbc.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE "+column+"=?",Long.class,id);return n==null?0:n;}catch(DataAccessException ex){return 0;}}
 private void validate(SystemRequest q){if(q.name()==null||q.name().isBlank()||q.code()==null||q.code().isBlank())throw BizException.badRequest("名称和编码不能为空");if(!q.code().matches("[A-Za-z0-9._-]+"))throw BizException.badRequest("编码仅允许字母、数字、点、下划线、中划线");}
 private void apply(ManagedSystem s,SystemRequest q){s.setName(q.name());s.setCode(q.code());s.setBusinessLine(nvl(q.businessLine()));s.setTier(q.tier()==null||q.tier().isBlank()?"P1":q.tier());s.setOwner(nvl(q.owner()));s.setArchitecture(nvl(q.architecture()));}
 private String nvl(String s){return s==null?"":s;}
}
