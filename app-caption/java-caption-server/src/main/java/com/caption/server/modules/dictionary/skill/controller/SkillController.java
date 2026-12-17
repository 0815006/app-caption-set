package com.caption.server.modules.dictionary.skill.controller;

import com.caption.server.common.api.Result;
import com.caption.server.common.security.RequireRole;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.entity.SkillRevision;
import com.caption.server.modules.dictionary.skill.dto.PublishSkillRequest;
import com.caption.server.modules.dictionary.skill.dto.RollbackSkillRequest;
import com.caption.server.modules.dictionary.skill.service.SkillService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 配置中心 Skill 管理与版本历史接口。 */
@RestController
@RequestMapping("/api/config/skills")
public class SkillController {

    private final SkillService service;

    public SkillController(SkillService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<SkillDefinition>> list() {
        return Result.ok(service.list(UserContext.require()));
    }

    @GetMapping("/{id}/revisions")
    public Result<List<SkillRevision>> revisions(@PathVariable Long id) {
        return Result.ok(service.revisions(UserContext.require(), id));
    }

    @PostMapping("/{id}/publish")
    @RequireRole(Role.ADMIN)
    public Result<SkillDefinition> publish(@PathVariable Long id,
            @RequestBody PublishSkillRequest req) {
        return Result.ok(service.publish(UserContext.require(), id, req));
    }

    @PostMapping("/{id}/rollback")
    @RequireRole(Role.ADMIN)
    public Result<SkillDefinition> rollback(@PathVariable Long id,
            @RequestBody RollbackSkillRequest req) {
        return Result.ok(service.rollback(UserContext.require(), id, req));
    }
}
