package com.caption.server.modules.dictionary.skill.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.entity.SkillRevision;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.dictionary.mapper.SkillRevisionMapper;
import com.caption.server.modules.dictionary.skill.dto.PublishSkillRequest;
import com.caption.server.modules.dictionary.skill.dto.RollbackSkillRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Skill 定义与不可篡改的版本历史：发布/回滚均生成新版本。 */
@Service
public class SkillService {

    private final SkillDefinitionMapper skillMapper;
    private final SkillRevisionMapper revisionMapper;
    private final AuditService auditService;

    public SkillService(SkillDefinitionMapper skillMapper, SkillRevisionMapper revisionMapper,
            AuditService auditService) {
        this.skillMapper = skillMapper;
        this.revisionMapper = revisionMapper;
        this.auditService = auditService;
    }

    public List<SkillDefinition> list(UserContext.CurrentUser user) {
        List<SkillDefinition> rows = skillMapper.selectList(new LambdaQueryWrapper<SkillDefinition>()
                .in(SkillDefinition::getTenantId, user.tenantId(), "")
                .orderByAsc(SkillDefinition::getId));
        Map<String, SkillDefinition> map = new LinkedHashMap<>();
        for (SkillDefinition row : rows) {
            SkillDefinition existing = map.get(row.getCode());
            if (existing == null || user.tenantId().equals(row.getTenantId())) {
                map.put(row.getCode(), row);
            }
        }
        return new ArrayList<>(map.values());
    }

    public List<SkillRevision> revisions(UserContext.CurrentUser user, Long skillId) {
        requireVisibleSkill(user, skillId);
        return revisionMapper.selectList(new LambdaQueryWrapper<SkillRevision>()
                .eq(SkillRevision::getSkillId, skillId)
                .orderByDesc(SkillRevision::getId));
    }

    @Transactional
    public SkillDefinition publish(UserContext.CurrentUser user, Long skillId,
            PublishSkillRequest req) {
        if (req.template() == null || req.template().isBlank()) {
            throw BizException.badRequest("模板内容不能为空");
        }
        SkillDefinition skill = requireVisibleSkill(user, skillId);
        String nextVersion = nextVersion(skill.getCurrentVersion());
        String role = req.role() == null || req.role().isBlank() ? skill.getRole() : req.role();
        SkillDefinition target = skill;
        if (skill.getTenantId().isEmpty()) {
            target = copyAsTenantOverride(skill, user.tenantId(), role, req.template(), nextVersion);
            skillMapper.insert(target);
        } else {
            skill.setRole(role);
            skill.setTemplate(req.template());
            skill.setCurrentVersion(nextVersion);
            skillMapper.updateById(skill);
        }
        insertRevision(target.getId(), nextVersion, role, req.template(),
                req.note() == null ? "" : req.note(), user.userId());
        auditService.record(user.userId(), "skill_publish", "skill",
                String.valueOf(target.getId()), "", "", "ok",
                target.getCode() + " -> " + nextVersion);
        return target;
    }

    @Transactional
    public SkillDefinition rollback(UserContext.CurrentUser user, Long skillId,
            RollbackSkillRequest req) {
        if (req.version() == null || req.version().isBlank()) {
            throw BizException.badRequest("回滚版本不能为空");
        }
        SkillDefinition skill = requireVisibleSkill(user, skillId);
        SkillRevision rev = revisionMapper.selectOne(new LambdaQueryWrapper<SkillRevision>()
                .eq(SkillRevision::getSkillId, skillId)
                .eq(SkillRevision::getVersion, req.version()));
        if (rev == null) {
            throw BizException.notFound("版本不存在: " + req.version());
        }
        String nextVersion = nextVersion(skill.getCurrentVersion());
        String role = rev.getRole() == null || rev.getRole().isBlank()
                ? skill.getRole() : rev.getRole();
        SkillDefinition target = skill;
        if (skill.getTenantId().isEmpty()) {
            target = copyAsTenantOverride(skill, user.tenantId(), role, rev.getTemplate(), nextVersion);
            skillMapper.insert(target);
        } else {
            skill.setRole(role);
            skill.setTemplate(rev.getTemplate());
            skill.setCurrentVersion(nextVersion);
            skillMapper.updateById(skill);
        }
        String note = req.note() == null || req.note().isBlank()
                ? "回滚至 " + req.version() : req.note();
        insertRevision(target.getId(), nextVersion, role, rev.getTemplate(), note,
                user.userId());
        auditService.record(user.userId(), "skill_rollback", "skill",
                String.valueOf(target.getId()), "", "", "ok",
                target.getCode() + " rollback " + req.version() + " -> " + nextVersion);
        return target;
    }

    private SkillDefinition copyAsTenantOverride(SkillDefinition src, String tenantId, String role, String template, String version) {
        SkillDefinition target = new SkillDefinition();
        target.setTenantId(tenantId);
        target.setCode(src.getCode());
        target.setName(src.getName());
        target.setDescription(src.getDescription());
        target.setRole(role);
        target.setTemplate(template);
        target.setCurrentVersion(version);
        target.setIsBuiltin(false);
        target.setEnabled(src.getEnabled());
        return target;
    }

    private void insertRevision(Long skillId, String version, String role, String template,
            String note, Long userId) {
        SkillRevision revision = new SkillRevision();
        revision.setSkillId(skillId);
        revision.setVersion(version);
        revision.setRole(role == null ? "" : role);
        revision.setTemplate(template);
        revision.setNote(note);
        revision.setCreatedBy(userId);
        revisionMapper.insert(revision);
    }

    private SkillDefinition requireVisibleSkill(UserContext.CurrentUser user, Long skillId) {
        SkillDefinition skill = skillMapper.selectById(skillId);
        if (skill == null || !(skill.getTenantId().isEmpty()
                || Objects.equals(skill.getTenantId(), user.tenantId()))) {
            throw BizException.notFound("Skill 不存在");
        }
        return skill;
    }

    /** v1.0 -> v1.1；无法解析时回退 v1.1。 */
    static String nextVersion(String current) {
        if (current == null || current.isBlank()) {
            return "v1.1";
        }
        String trimmed = current.trim();
        if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            trimmed = trimmed.substring(1);
        }
        String[] parts = trimmed.split("\\.");
        try {
            int major = parts.length > 0 ? Integer.parseInt(parts[0]) : 1;
            int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            return "v" + major + "." + (minor + 1);
        } catch (NumberFormatException ex) {
            return "v1.1";
        }
    }
}
