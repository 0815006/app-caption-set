package com.caption.server.modules.ops.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.api.ErrorCode;
import com.caption.server.common.exception.BizException;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.*;
import com.caption.server.modules.dictionary.mapper.*;
import com.caption.server.modules.ops.dto.*;
import com.caption.server.modules.ops.entity.*;
import com.caption.server.modules.ops.mapper.*;
import com.caption.server.modules.ops.storage.*;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.service.SystemService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service public class OpsFileService {
 private final OpsFileMapper files;private final OpsFileVersionMapper versions;private final OpsBatchService batches;
 private final SystemService systems;private final FileStorageService storage;private final FileTextExtractor extractor;private final CaptionFileProperties props;private final AuditService audit;private final FileCategoryMapper categories;private final BusinessPeriodMapper periods;
 public OpsFileService(OpsFileMapper f,OpsFileVersionMapper v,OpsBatchService b,SystemService s,FileStorageService st,FileTextExtractor ex,CaptionFileProperties p,AuditService a,FileCategoryMapper c,BusinessPeriodMapper bp){files=f;versions=v;batches=b;systems=s;storage=st;extractor=ex;props=p;audit=a;categories=c;periods=bp;}
 public OpsFile requireOwned(UserContext.CurrentUser u,Long id){OpsFile f=files.selectById(id);if(f==null||Boolean.TRUE.equals(f.getDeleted())||!u.tenantId().equals(f.getTenantId()))throw BizException.notFound("文件不存在");return f;}
 @Transactional public OpsFileView upload(UserContext.CurrentUser u,Long batchId,MultipartFile file,Long categoryId,Long periodId,String captureWindow,String remark){
  if(file==null||file.isEmpty())throw BizException.badRequest("文件内容不能为空");
  try{return create(u,batchId,file.getOriginalFilename(),file.getContentType(),file.getBytes(),categoryId,periodId,captureWindow,remark,"UPLOAD");}
  catch(FileValidationException ex){throw mapValidation(ex);}catch(java.io.IOException ex){throw new IllegalStateException("读取上传文件失败",ex);}
 }
 @Transactional public OpsFileView paste(UserContext.CurrentUser u,Long batchId,PasteFileRequest q){
  if(q.content()==null||q.content().isBlank())throw BizException.badRequest("正文不能为空");
  try{return create(u,batchId,q.fileName()==null?"paste.txt":q.fileName(),"text/plain",q.content().getBytes(StandardCharsets.UTF_8),q.categoryId(),q.periodId(),q.captureWindow(),q.remark(),"PASTE");}
  catch(FileValidationException ex){throw mapValidation(ex);}
 }
 private OpsFileView create(UserContext.CurrentUser u,Long batchId,String name,String contentType,byte[] bytes,Long categoryId,Long periodId,String window,String remark,String source){
  OpsBatch b=batches.requireOwned(u,batchId);ManagedSystem sys=systems.requireOwned(u,b.getSystemId());requireOwnedCategory(u,categoryId);requireOwnedPeriod(u,periodId);
  OpsFile f=new OpsFile();f.setTenantId(u.tenantId());f.setSystemId(sys.getId());f.setBatchId(batchId);f.setFileName(name);f.setCategoryId(categoryId);f.setPeriodId(periodId);f.setCaptureWindow(nvl(window));f.setRemark(nvl(remark));f.setContentType(nvl(contentType));f.setVersion(1);f.setStatus("pending");f.setSourceType(source);f.setDeleted(false);f.setUploadedBy(u.userId());f.setUploadedAt(System.currentTimeMillis());
  files.insert(f);
  StoredFile stored=storage.store(u.tenantId(),sys.getCode(),batchId,f.getId(),1,name,bytes,source);
  f.setSafeName(stored.safeName());f.setStoragePath(stored.relativePath());f.setSizeBytes(stored.sizeBytes());f.setChecksumSha256(stored.checksumSha256());files.updateById(f);
  addVersion(f,1,stored.relativePath(),stored.sizeBytes(),stored.checksumSha256(),"初始版本",u.userId());
  audit.record(u.userId(),"file_upload","file",String.valueOf(f.getId()),"","","ok",name);return OpsFileView.of(f);
 }
 public String content(UserContext.CurrentUser u,Long id){return storage.readText(requireOwned(u,id).getStoragePath(),Integer.MAX_VALUE);}
 public AgentFileContentView agentContent(long userId,String tenantId,long fileId,Integer requestedOffset,Integer requestedLimit){
  OpsFile f=files.selectById(fileId);if(f==null||Boolean.TRUE.equals(f.getDeleted())||!tenantId.equals(f.getTenantId())||!Long.valueOf(userId).equals(f.getUploadedBy()))throw BizException.notFound("文件不存在");
  String text=extractor.extract(storage.resolveSafe(f.getStoragePath()),f.getFileName());
  int offset=Math.max(0,requestedOffset==null?0:requestedOffset);int limit=requestedLimit==null?props.getAgentReadDefaultChars():requestedLimit;
  limit=Math.max(1,Math.min(limit,props.getAgentReadMaxChars()));int start=Math.min(offset,text.length());int end=Math.min(start+limit,text.length());
  boolean truncated=end<text.length();Integer nextOffset=truncated?end:null;
  return new AgentFileContentView(f.getId(),f.getFileName(),f.getContentType(),f.getVersion()==null?1:f.getVersion(),text.substring(start,end),start,limit,text.length(),truncated,nextOffset,f.getChecksumSha256());
 }
 @Transactional public OpsFileView update(UserContext.CurrentUser u,Long id,UpdateFileRequest q){
  OpsFile f=requireOwned(u,id);if(q.content()==null){if(q.remark()!=null){f.setRemark(q.remark());files.updateById(f);}return OpsFileView.of(f);}
  ManagedSystem sys=systems.requireOwned(u,f.getSystemId());int next=(f.getVersion()==null?1:f.getVersion())+1;
  try{
   StoredFile stored=storage.store(u.tenantId(),sys.getCode(),f.getBatchId(),f.getId(),next,f.getFileName(),q.content().getBytes(StandardCharsets.UTF_8),f.getSourceType());
   f.setVersion(next);f.setStoragePath(stored.relativePath());f.setSizeBytes(stored.sizeBytes());f.setChecksumSha256(stored.checksumSha256());if(q.remark()!=null)f.setRemark(q.remark());files.updateById(f);
   addVersion(f,next,stored.relativePath(),stored.sizeBytes(),stored.checksumSha256(),q.remark()==null?"内容编辑":q.remark(),u.userId());
   audit.record(u.userId(),"file_edit","file",String.valueOf(id),"","","ok","v"+next);return OpsFileView.of(f);
  }catch(FileValidationException ex){throw mapValidation(ex);}
 }
 @Transactional public void delete(UserContext.CurrentUser u,Long id){
  OpsFile f=requireOwned(u,id);List<OpsFileVersion> all=versions.selectList(new LambdaQueryWrapper<OpsFileVersion>().eq(OpsFileVersion::getFileId,id));
  for(OpsFileVersion v:all)storage.archiveAndRemove(v.getStoragePath());if(all.isEmpty())storage.archiveAndRemove(f.getStoragePath());
  f.setDeleted(true);files.updateById(f);audit.record(u.userId(),"file_delete","file",String.valueOf(id),"","","ok",f.getFileName());
 }
 public List<OpsFileVersion> versions(UserContext.CurrentUser u,Long id){requireOwned(u,id);return versions.selectList(new LambdaQueryWrapper<OpsFileVersion>().eq(OpsFileVersion::getFileId,id).orderByDesc(OpsFileVersion::getVersion));}
 public void parse(UserContext.CurrentUser u,Long id){requireOwned(u,id);throw new BizException(ErrorCode.UPSTREAM_ERROR,"DOC_PARSE_UNAVAILABLE",501);}
 private void requireOwnedCategory(UserContext.CurrentUser u,Long id){if(id==null)return;FileCategory c=categories.selectById(id);if(c==null||(c.getTenantId()!=null&&!c.getTenantId().isEmpty()&&!u.tenantId().equals(c.getTenantId())))throw BizException.badRequest("文件类目不存在或无权访问");}
 private void requireOwnedPeriod(UserContext.CurrentUser u,Long id){if(id==null)return;BusinessPeriod p=periods.selectById(id);if(p==null||(p.getTenantId()!=null&&!p.getTenantId().isEmpty()&&!u.tenantId().equals(p.getTenantId())))throw BizException.badRequest("业务时期不存在或无权访问");}
 private void addVersion(OpsFile f,int ver,String path,long size,String sum,String note,long by){OpsFileVersion v=new OpsFileVersion();v.setFileId(f.getId());v.setVersion(ver);v.setStoragePath(path);v.setSizeBytes(size);v.setChecksumSha256(sum);v.setNote(note);v.setCreatedBy(by);versions.insert(v);}
 private BizException mapValidation(FileValidationException ex){if(ex.getMessage().contains("大小"))return BizException.payloadTooLarge(ex.getMessage());if(ex.getMessage().contains("类型"))return BizException.unsupportedMediaType(ex.getMessage());return BizException.badRequest(ex.getMessage());}
 private String nvl(String s){return s==null?"":s;}
}
