package com.caption.server.modules.system.controller;

import com.caption.server.common.api.Result;
import com.caption.server.common.security.*;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.system.dto.*;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.service.SystemService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/systems")
public class SystemController {
 private final SystemService service; public SystemController(SystemService s){service=s;}
 @GetMapping public Result<List<ManagedSystem>> list(@RequestParam(required=false) String keyword){return Result.ok(service.list(UserContext.require(),keyword));}
 @GetMapping("/{id}") public Result<SystemView> detail(@PathVariable Long id){return Result.ok(service.detail(UserContext.require(),id));}
 @PostMapping @RequireRole({Role.OPS_ENGINEER,Role.ARCHITECT,Role.ADMIN}) public Result<SystemView> create(@RequestBody SystemRequest q){return Result.ok(service.create(UserContext.require(),q));}
 @PutMapping("/{id}") @RequireRole({Role.OPS_ENGINEER,Role.ARCHITECT,Role.ADMIN}) public Result<SystemView> update(@PathVariable Long id,@RequestBody SystemRequest q){return Result.ok(service.update(UserContext.require(),id,q));}
 @DeleteMapping("/{id}") @RequireRole({Role.OPS_ENGINEER,Role.ARCHITECT,Role.ADMIN}) public Result<Void> delete(@PathVariable Long id){service.delete(UserContext.require(),id);return Result.ok(null);}
 @PutMapping("/{id}/metrics") @RequireRole({Role.OPS_ENGINEER,Role.ARCHITECT,Role.ADMIN}) public Result<SystemView> metrics(@PathVariable Long id,@RequestBody MetricBindingRequest q){return Result.ok(service.bindMetrics(UserContext.require(),id,q));}
}
