package com.caption.server.modules.dictionary.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.common.exception.BizException;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.dto.CategoryRequest;
import com.caption.server.modules.dictionary.dto.MetricRequest;
import com.caption.server.modules.dictionary.dto.PeriodRequest;
import com.caption.server.modules.dictionary.entity.BusinessPeriod;
import com.caption.server.modules.dictionary.entity.FileCategory;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.mapper.BusinessPeriodMapper;
import com.caption.server.modules.dictionary.mapper.FileCategoryMapper;
import com.caption.server.modules.dictionary.mapper.MetricDefinitionMapper;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.audit.service.AuditService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 配置中心字典：指标 / 业务时期 / 文件类目（当前租户优先，全局默认回退）。 */
@Service
public class DictionaryService {

    private final MetricDefinitionMapper metricMapper;
    private final BusinessPeriodMapper periodMapper;
    private final FileCategoryMapper categoryMapper;
    private final SkillDefinitionMapper skillMapper;
    private final AuditService auditService;

    public DictionaryService(MetricDefinitionMapper metricMapper,
            BusinessPeriodMapper periodMapper, FileCategoryMapper categoryMapper,
            SkillDefinitionMapper skillMapper, AuditService auditService) {
        this.metricMapper = metricMapper;
        this.periodMapper = periodMapper;
        this.categoryMapper = categoryMapper;
        this.skillMapper = skillMapper;
        this.auditService = auditService;
    }

    // ===== 指标 =====

    public List<MetricDefinition> listMetrics(UserContext.CurrentUser user) {
        List<MetricDefinition> rows = metricMapper.selectList(
                new LambdaQueryWrapper<MetricDefinition>()
                        .in(MetricDefinition::getTenantId, user.tenantId(), "")
                        .orderByAsc(MetricDefinition::getSortOrder));
        return dedupeByCode(rows, MetricDefinition::getCode,
                MetricDefinition::getTenantId, user.tenantId());
    }

    @Transactional
    public MetricDefinition createMetric(UserContext.CurrentUser user, MetricRequest req) {
        requireText(req.code(), "指标编码不能为空");
        requireText(req.name(), "指标名称不能为空");
        if (findVisibleMetric(user, req.code()) != null) {
            throw BizException.conflict("指标编码已存在: " + req.code());
        }
        MetricDefinition entity = new MetricDefinition();
        entity.setTenantId(user.tenantId());
        entity.setCode(req.code().trim());
        applyMetric(entity, req);
        metricMapper.insert(entity);
        auditService.record(user.userId(), "config_update", "metric", String.valueOf(entity.getId()),
                "", "", "ok", "create metric " + entity.getCode());
        return entity;
    }

    @Transactional
    public MetricDefinition updateMetric(UserContext.CurrentUser user, Long id, MetricRequest req) {
        MetricDefinition existing = requireVisibleMetric(user, id);
        boolean global = existing.getTenantId().isEmpty();
        boolean mandatory = Boolean.TRUE.equals(existing.getIsMandatory());
        MetricDefinition target = existing;
        if (global) {
            // 全局默认被租户修改时复制为租户覆盖行，不影响其它租户
            target = new MetricDefinition();
            target.setTenantId(user.tenantId());
            target.setCode(existing.getCode());
            target.setIsMandatory(existing.getIsMandatory());
            applyMetric(target, req);
            target.setCode(mandatory || isBlank(req.code()) ? existing.getCode() : req.code().trim());
            metricMapper.insert(target);
        } else {
            if (!mandatory && !isBlank(req.code()) && !req.code().trim().equals(existing.getCode())) {
                if (findVisibleMetric(user, req.code()) != null) {
                    throw BizException.conflict("指标编码已存在: " + req.code());
                }
                existing.setCode(req.code().trim());
            }
            applyMetric(existing, req);
            metricMapper.updateById(existing);
        }
        auditService.record(user.userId(), "config_update", "metric", String.valueOf(target.getId()),
                "", "", "ok", "update metric " + target.getCode());
        return target;
    }

    @Transactional
    public void deleteMetric(UserContext.CurrentUser user, Long id) {
        MetricDefinition existing = requireVisibleMetric(user, id);
        if (Boolean.TRUE.equals(existing.getIsMandatory())) {
            throw BizException.conflict("MANDATORY_METRIC_IMMUTABLE: 必选指标不可删除");
        }
        if (existing.getTenantId().isEmpty()) {
            throw BizException.conflict("全局默认指标不可删除");
        }
        metricMapper.deleteById(id);
        auditService.record(user.userId(), "config_update", "metric", String.valueOf(id),
                "", "", "ok", "delete metric " + existing.getCode());
    }

    private void applyMetric(MetricDefinition entity, MetricRequest req) {
        if (req.name() != null) {
            entity.setName(req.name());
        }
        if (req.dimension() != null) {
            entity.setDimension(req.dimension());
        }
        if (req.unit() != null) {
            entity.setUnit(req.unit());
        }
        if (req.warnThreshold() != null) {
            entity.setWarnThreshold(req.warnThreshold());
        }
        if (req.critThreshold() != null) {
            entity.setCritThreshold(req.critThreshold());
        }
        if (req.weight() != null) {
            entity.setWeight(req.weight());
        }
        if (req.isMandatory() != null && entity.getIsMandatory() == null) {
            entity.setIsMandatory(req.isMandatory());
        }
        if (req.promptHint() != null) {
            entity.setPromptHint(req.promptHint());
        }
        if (req.sortOrder() != null) {
            entity.setSortOrder(req.sortOrder());
        }
        if (req.enabled() != null) {
            entity.setEnabled(req.enabled());
        }
        if (entity.getWeight() == null) {
            entity.setWeight(5);
        }
        if (entity.getIsMandatory() == null) {
            entity.setIsMandatory(false);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(100);
        }
        if (entity.getEnabled() == null) {
            entity.setEnabled(true);
        }
    }

    private MetricDefinition findVisibleMetric(UserContext.CurrentUser user, String code) {
        List<MetricDefinition> rows = metricMapper.selectList(
                new LambdaQueryWrapper<MetricDefinition>()
                        .eq(MetricDefinition::getCode, code)
                        .in(MetricDefinition::getTenantId, user.tenantId(), ""));
        return rows.stream().filter(r -> user.tenantId().equals(r.getTenantId())).findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0));
    }

    private MetricDefinition requireVisibleMetric(UserContext.CurrentUser user, Long id) {
        MetricDefinition existing = metricMapper.selectById(id);
        if (existing == null || !(existing.getTenantId().isEmpty()
                || Objects.equals(existing.getTenantId(), user.tenantId()))) {
            throw BizException.notFound("指标不存在");
        }
        return existing;
    }

    // ===== 业务时期 =====

    public List<BusinessPeriod> listPeriods(UserContext.CurrentUser user) {
        List<BusinessPeriod> rows = periodMapper.selectList(
                new LambdaQueryWrapper<BusinessPeriod>()
                        .in(BusinessPeriod::getTenantId, user.tenantId(), "")
                        .orderByAsc(BusinessPeriod::getSortOrder));
        return dedupeByCode(rows, BusinessPeriod::getCode,
                BusinessPeriod::getTenantId, user.tenantId());
    }

    @Transactional
    public BusinessPeriod createPeriod(UserContext.CurrentUser user, PeriodRequest req) {
        requireText(req.code(), "时期编码不能为空");
        requireText(req.name(), "时期名称不能为空");
        if (findVisiblePeriod(user, req.code()) != null) {
            throw BizException.conflict("时期编码已存在: " + req.code());
        }
        BusinessPeriod entity = new BusinessPeriod();
        entity.setTenantId(user.tenantId());
        entity.setCode(req.code().trim());
        applyPeriod(entity, req);
        periodMapper.insert(entity);
        auditService.record(user.userId(), "config_update", "period", String.valueOf(entity.getId()),
                "", "", "ok", "create period " + entity.getCode());
        return entity;
    }

    @Transactional
    public BusinessPeriod updatePeriod(UserContext.CurrentUser user, Long id, PeriodRequest req) {
        BusinessPeriod existing = requireVisiblePeriod(user, id);
        BusinessPeriod target = existing;
        if (existing.getTenantId().isEmpty()) {
            target = new BusinessPeriod();
            target.setTenantId(user.tenantId());
            target.setCode(isBlank(req.code()) ? existing.getCode() : req.code().trim());
            applyPeriod(target, req);
            periodMapper.insert(target);
        } else {
            if (!isBlank(req.code()) && !req.code().trim().equals(existing.getCode())) {
                if (findVisiblePeriod(user, req.code()) != null) {
                    throw BizException.conflict("时期编码已存在: " + req.code());
                }
                existing.setCode(req.code().trim());
            }
            applyPeriod(existing, req);
            periodMapper.updateById(existing);
        }
        auditService.record(user.userId(), "config_update", "period", String.valueOf(target.getId()),
                "", "", "ok", "update period " + target.getCode());
        return target;
    }

    @Transactional
    public void deletePeriod(UserContext.CurrentUser user, Long id) {
        BusinessPeriod existing = requireVisiblePeriod(user, id);
        if (existing.getTenantId().isEmpty()) {
            throw BizException.conflict("全局默认时期不可删除");
        }
        periodMapper.deleteById(id);
        auditService.record(user.userId(), "config_update", "period", String.valueOf(id),
                "", "", "ok", "delete period " + existing.getCode());
    }

    private void applyPeriod(BusinessPeriod entity, PeriodRequest req) {
        if (req.name() != null) {
            entity.setName(req.name());
        }
        if (req.importance() != null) {
            entity.setImportance(req.importance());
        }
        if (req.defaultMultiplier() != null) {
            entity.setDefaultMultiplier(req.defaultMultiplier());
        }
        if (req.sortOrder() != null) {
            entity.setSortOrder(req.sortOrder());
        }
        if (req.enabled() != null) {
            entity.setEnabled(req.enabled());
        }
        if (entity.getImportance() == null) {
            entity.setImportance("普通");
        }
        if (entity.getDefaultMultiplier() == null) {
            entity.setDefaultMultiplier(BigDecimal.ONE);
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(100);
        }
        if (entity.getEnabled() == null) {
            entity.setEnabled(true);
        }
    }

    private BusinessPeriod findVisiblePeriod(UserContext.CurrentUser user, String code) {
        List<BusinessPeriod> rows = periodMapper.selectList(
                new LambdaQueryWrapper<BusinessPeriod>()
                        .eq(BusinessPeriod::getCode, code)
                        .in(BusinessPeriod::getTenantId, user.tenantId(), ""));
        return rows.stream().filter(r -> user.tenantId().equals(r.getTenantId())).findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0));
    }

    private BusinessPeriod requireVisiblePeriod(UserContext.CurrentUser user, Long id) {
        BusinessPeriod existing = periodMapper.selectById(id);
        if (existing == null || !(existing.getTenantId().isEmpty()
                || Objects.equals(existing.getTenantId(), user.tenantId()))) {
            throw BizException.notFound("业务时期不存在");
        }
        return existing;
    }

    // ===== 文件类目 =====

    public List<FileCategory> listCategories(UserContext.CurrentUser user) {
        List<FileCategory> rows = categoryMapper.selectList(
                new LambdaQueryWrapper<FileCategory>()
                        .in(FileCategory::getTenantId, user.tenantId(), "")
                        .orderByAsc(FileCategory::getSortOrder));
        return dedupeByCode(rows, FileCategory::getCode,
                FileCategory::getTenantId, user.tenantId());
    }

    @Transactional
    public FileCategory createCategory(UserContext.CurrentUser user, CategoryRequest req) {
        requireText(req.code(), "类目编码不能为空");
        requireText(req.name(), "类目名称不能为空");
        validateBoundSkill(user, req.boundSkillId());
        if (findVisibleCategory(user, req.code()) != null) {
            throw BizException.conflict("类目编码已存在: " + req.code());
        }
        FileCategory entity = new FileCategory();
        entity.setTenantId(user.tenantId());
        entity.setCode(req.code().trim());
        applyCategory(entity, req);
        categoryMapper.insert(entity);
        auditService.record(user.userId(), "config_update", "category", String.valueOf(entity.getId()),
                "", "", "ok", "create category " + entity.getCode());
        return entity;
    }

    @Transactional
    public FileCategory updateCategory(UserContext.CurrentUser user, Long id, CategoryRequest req) {
        FileCategory existing = requireVisibleCategory(user, id);
        validateBoundSkill(user, req.boundSkillId());
        FileCategory target = existing;
        if (existing.getTenantId().isEmpty()) {
            target = new FileCategory();
            target.setTenantId(user.tenantId());
            target.setCode(isBlank(req.code()) ? existing.getCode() : req.code().trim());
            applyCategory(target, req);
            categoryMapper.insert(target);
        } else {
            if (!isBlank(req.code()) && !req.code().trim().equals(existing.getCode())) {
                if (findVisibleCategory(user, req.code()) != null) {
                    throw BizException.conflict("类目编码已存在: " + req.code());
                }
                existing.setCode(req.code().trim());
            }
            applyCategory(existing, req);
            categoryMapper.updateById(existing);
        }
        auditService.record(user.userId(), "config_update", "category", String.valueOf(target.getId()),
                "", "", "ok", "update category " + target.getCode());
        return target;
    }

    @Transactional
    public void deleteCategory(UserContext.CurrentUser user, Long id) {
        FileCategory existing = requireVisibleCategory(user, id);
        if (existing.getTenantId().isEmpty()) {
            throw BizException.conflict("全局默认类目不可删除");
        }
        categoryMapper.deleteById(id);
        auditService.record(user.userId(), "config_update", "category", String.valueOf(id),
                "", "", "ok", "delete category " + existing.getCode());
    }

    private void validateBoundSkill(UserContext.CurrentUser user, Long boundSkillId) {
        if (boundSkillId == null) {
            return;
        }
        SkillDefinition skill = skillMapper.selectById(boundSkillId);
        if (skill == null || !(skill.getTenantId().isEmpty()
                || Objects.equals(skill.getTenantId(), user.tenantId()))) {
            throw BizException.badRequest("绑定的 Skill 不存在: " + boundSkillId);
        }
    }

    private void applyCategory(FileCategory entity, CategoryRequest req) {
        if (req.name() != null) {
            entity.setName(req.name());
        }
        if (req.boundSkillId() != null) {
            entity.setBoundSkillId(req.boundSkillId());
        }
        if (req.description() != null) {
            entity.setDescription(req.description());
        }
        if (req.sortOrder() != null) {
            entity.setSortOrder(req.sortOrder());
        }
        if (req.enabled() != null) {
            entity.setEnabled(req.enabled());
        }
        if (entity.getDescription() == null) {
            entity.setDescription("");
        }
        if (entity.getSortOrder() == null) {
            entity.setSortOrder(100);
        }
        if (entity.getEnabled() == null) {
            entity.setEnabled(true);
        }
    }

    private FileCategory findVisibleCategory(UserContext.CurrentUser user, String code) {
        List<FileCategory> rows = categoryMapper.selectList(
                new LambdaQueryWrapper<FileCategory>()
                        .eq(FileCategory::getCode, code)
                        .in(FileCategory::getTenantId, user.tenantId(), ""));
        return rows.stream().filter(r -> user.tenantId().equals(r.getTenantId())).findFirst()
                .orElse(rows.isEmpty() ? null : rows.get(0));
    }

    private FileCategory requireVisibleCategory(UserContext.CurrentUser user, Long id) {
        FileCategory existing = categoryMapper.selectById(id);
        if (existing == null || !(existing.getTenantId().isEmpty()
                || Objects.equals(existing.getTenantId(), user.tenantId()))) {
            throw BizException.notFound("文件类目不存在");
        }
        return existing;
    }

    // ===== 通用工具 =====

    private static <T> List<T> dedupeByCode(List<T> rows, Function<T, String> codeFn,
            Function<T, String> tenantFn, String tenantId) {
        Map<String, T> map = new LinkedHashMap<>();
        for (T row : rows) {
            String code = codeFn.apply(row);
            T existing = map.get(code);
            if (existing == null || tenantId.equals(tenantFn.apply(row))) {
                map.put(code, row);
            }
        }
        return new ArrayList<>(map.values());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void requireText(String value, String message) {
        if (isBlank(value)) {
            throw BizException.badRequest(message);
        }
    }
}
