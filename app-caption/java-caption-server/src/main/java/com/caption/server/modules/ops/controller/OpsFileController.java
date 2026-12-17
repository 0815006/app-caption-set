package com.caption.server.modules.ops.controller;
import com.caption.server.common.api.Result;import com.caption.server.common.security.*;import com.caption.server.modules.auth.UserContext;import com.caption.server.modules.ops.dto.*;import com.caption.server.modules.ops.entity.OpsFileVersion;import com.caption.server.modules.ops.service.OpsFileService;import java.util.List;import org.springframework.http.MediaType;import org.springframework.web.bind.annotation.*;import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/api/ops") public class OpsFileController{
 private final OpsFileService service;public OpsFileController(OpsFileService s){service=s;}
 @PostMapping(value="/batches/{id}/files",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<OpsFileView> upload(@PathVariable Long id,@RequestPart("file")MultipartFile file,@RequestParam(required=false)Long categoryId,@RequestParam(required=false)Long periodId,@RequestParam(required=false)String captureWindow,@RequestParam(required=false)String remark){return Result.ok(service.upload(UserContext.require(),id,file,categoryId,periodId,captureWindow,remark));}
 @PostMapping(value="/batches/{id}/files",consumes=MediaType.APPLICATION_JSON_VALUE) @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<OpsFileView> paste(@PathVariable Long id,@RequestBody PasteFileRequest q){return Result.ok(service.paste(UserContext.require(),id,q));}
 @GetMapping("/files/{id}") public Result<OpsFileView> get(@PathVariable Long id){var u=UserContext.require();return Result.ok(OpsFileView.of(service.requireOwned(u,id)));}
 @GetMapping("/files/{id}/content") public Result<String> content(@PathVariable Long id){return Result.ok(service.content(UserContext.require(),id));}
 @PutMapping("/files/{id}") @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<OpsFileView> update(@PathVariable Long id,@RequestBody UpdateFileRequest q){return Result.ok(service.update(UserContext.require(),id,q));}
 @DeleteMapping("/files/{id}") @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<Void> delete(@PathVariable Long id){service.delete(UserContext.require(),id);return Result.ok(null);}
 @GetMapping("/files/{id}/versions") public Result<List<OpsFileVersion>> versions(@PathVariable Long id){return Result.ok(service.versions(UserContext.require(),id));}
 @PostMapping("/files/{id}/parse") @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<Void> parse(@PathVariable Long id){service.parse(UserContext.require(),id);return Result.ok(null);}
}
