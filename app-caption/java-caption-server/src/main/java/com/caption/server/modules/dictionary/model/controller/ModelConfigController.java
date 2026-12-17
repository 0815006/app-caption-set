package com.caption.server.modules.dictionary.model.controller;

import com.caption.server.common.api.Result;
import com.caption.server.common.security.RequireRole;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.model.dto.*;
import com.caption.server.modules.dictionary.model.entity.ModelStageBinding;
import com.caption.server.modules.dictionary.model.service.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/config")
public class ModelConfigController {
    private final ModelRoutingService models; private final ModelPingService ping; private final CaptionSettingService settings; private final TokenUsageService usage;
    public ModelConfigController(ModelRoutingService m,ModelPingService p,CaptionSettingService s,TokenUsageService u){models=m;ping=p;settings=s;usage=u;}

    @GetMapping("/models") @RequireRole(Role.ADMIN) public Result<List<ModelRoutingView>> list(){return Result.ok(models.list(UserContext.require()));}
    @PostMapping("/models") @RequireRole(Role.ADMIN) public Result<ModelRoutingView> create(@RequestBody ModelRoutingRequest req){return Result.ok(models.create(UserContext.require(),req));}
    @PutMapping("/models/{id}") @RequireRole(Role.ADMIN) public Result<ModelRoutingView> update(@PathVariable Long id,@RequestBody ModelRoutingRequest req){return Result.ok(models.update(UserContext.require(),id,req));}
    @DeleteMapping("/models/{id}") @RequireRole(Role.ADMIN) public Result<Void> delete(@PathVariable Long id){models.delete(UserContext.require(),id);return Result.ok(null);}
    @PostMapping("/models/{id}/ping") @RequireRole(Role.ADMIN) public Result<PingResult> ping(@PathVariable Long id){var u=UserContext.require();return Result.ok(ping.ping(models.requireOwned(u,id)));}
    @GetMapping("/model-stages") @RequireRole(Role.ADMIN) public Result<List<ModelStageBinding>> stages(){return Result.ok(models.stages(UserContext.require()));}
    @PutMapping("/model-stages") @RequireRole(Role.ADMIN) public Result<List<ModelStageBinding>> saveStages(@RequestBody List<ModelStageBinding> body){return Result.ok(models.saveStages(UserContext.require(),body));}
    @GetMapping("/settings") @RequireRole(Role.ADMIN) public Result<Map<String,String>> settings(){return Result.ok(settings.get(UserContext.require()));}
    @PutMapping("/settings") @RequireRole(Role.ADMIN) public Result<Map<String,String>> saveSettings(@RequestBody Map<String,String> body){return Result.ok(settings.save(UserContext.require(),body));}
    @GetMapping("/token-usage") public Result<TokenUsageView> usage(@RequestParam(required=false) Long from,@RequestParam(required=false) Long to,@RequestParam(required=false) Long systemId){return Result.ok(usage.aggregate(UserContext.require().tenantId(),from,to,systemId));}
}
