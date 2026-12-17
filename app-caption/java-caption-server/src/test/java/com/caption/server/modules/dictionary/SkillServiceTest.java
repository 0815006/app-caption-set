package com.caption.server.modules.dictionary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.entity.SkillRevision;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.dictionary.mapper.SkillRevisionMapper;
import com.caption.server.modules.dictionary.skill.dto.PublishSkillRequest;
import com.caption.server.modules.dictionary.skill.dto.RollbackSkillRequest;
import com.caption.server.modules.dictionary.skill.service.SkillService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class SkillServiceTest {

    @Autowired private SkillService service;
    @Autowired private SkillDefinitionMapper skillMapper;
    @Autowired private SkillRevisionMapper revisionMapper;

    private final UserContext.CurrentUser admin = new UserContext.CurrentUser(1L, "t-1", "admin", Role.ADMIN);
    private SkillDefinition skill;

    @BeforeEach
    void setUp() {
        revisionMapper.delete(null);
        skillMapper.delete(new LambdaQueryWrapper<SkillDefinition>().eq(SkillDefinition::getTenantId, "t-1"));
        skill = new SkillDefinition();
        skill.setTenantId("t-1");
        skill.setCode("TEST_SKILL");
        skill.setName("测试");
        skill.setRole("分析");
        skill.setTemplate("旧模板 {{system}}");
        skill.setCurrentVersion("v1.0");
        skill.setIsBuiltin(false);
        skill.setEnabled(true);
        skillMapper.insert(skill);
        SkillRevision rev = new SkillRevision();
        rev.setSkillId(skill.getId());
        rev.setVersion("v1.0");
        rev.setRole("分析");
        rev.setTemplate("旧模板 {{system}}");
        rev.setNote("初始");
        rev.setCreatedBy(1L);
        revisionMapper.insert(rev);
    }

    @Test
    void publishIncrementsVersionAndPreservesHistory() {
        SkillDefinition updated = service.publish(admin, skill.getId(), new PublishSkillRequest("分析", "新模板", "升级"));
        assertThat(updated.getCurrentVersion()).isEqualTo("v1.1");
        List<SkillRevision> revisions = service.revisions(admin, skill.getId());
        assertThat(revisions).hasSize(2);
        assertThat(revisions).anyMatch(r -> "v1.0".equals(r.getVersion()) && "旧模板 {{system}}".equals(r.getTemplate()));
        assertThat(revisions).anyMatch(r -> "v1.1".equals(r.getVersion()) && "新模板".equals(r.getTemplate()));
    }

    @Test
    void rollbackCreatesNewVersionWithOldTemplate() {
        service.publish(admin, skill.getId(), new PublishSkillRequest("分析", "新模板", "升级"));
        SkillDefinition rolled = service.rollback(admin, skill.getId(), new RollbackSkillRequest("v1.0", "恢复"));
        assertThat(rolled.getCurrentVersion()).isEqualTo("v1.2");
        assertThat(rolled.getTemplate()).isEqualTo("旧模板 {{system}}");
        assertThat(service.revisions(admin, skill.getId())).hasSize(3);
    }

    @Test
    void rejectsMissingVersionAndBlankTemplate() {
        assertThatThrownBy(() -> service.rollback(admin, skill.getId(), new RollbackSkillRequest("v9.9", "x")))
                .isInstanceOf(BizException.class).extracting("httpStatus").isEqualTo(404);
        assertThatThrownBy(() -> service.publish(admin, skill.getId(), new PublishSkillRequest("分析", " ", "x")))
                .isInstanceOf(BizException.class).extracting("httpStatus").isEqualTo(400);
    }
}
