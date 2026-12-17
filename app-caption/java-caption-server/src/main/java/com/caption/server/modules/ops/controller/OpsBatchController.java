package com.caption.server.modules.ops.controller;
import com.caption.server.common.api.Result;import com.caption.server.common.security.*;import com.caption.server.modules.auth.UserContext;import com.caption.server.modules.ops.dto.*;import com.caption.server.modules.ops.entity.OpsBatch;import com.caption.server.modules.ops.service.*;import java.util.List;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/ops/batches") public class OpsBatchController{
 private final OpsBatchService batches;private final OpsFileService files;public OpsBatchController(OpsBatchService b,OpsFileService f){batches=b;files=f;}
 @GetMapping public Result<List<OpsBatch>> list(@RequestParam(required=false)Long systemId){return Result.ok(batches.list(UserContext.require(),systemId));}
 @PostMapping @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<OpsBatch> create(@RequestBody BatchRequest q){return Result.ok(batches.create(UserContext.require(),q));}
 @PutMapping("/{id}") @RequireRole({Role.OPS_ENGINEER,Role.ADMIN}) public Result<OpsBatch> update(@PathVariable Long id,@RequestBody BatchRequest q){return Result.ok(batches.update(UserContext.require(),id,q));}
 @GetMapping("/{id}/files") public Result<BatchFilesView> files(@PathVariable Long id){return Result.ok(batches.batchFiles(UserContext.require(),id));}
}
