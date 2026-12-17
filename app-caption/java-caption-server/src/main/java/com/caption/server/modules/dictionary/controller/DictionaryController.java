package com.caption.server.modules.dictionary.controller;

import com.caption.server.common.api.Result;
import com.caption.server.common.security.RequireRole;
import com.caption.server.common.security.Role;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.dto.CategoryRequest;
import com.caption.server.modules.dictionary.dto.MetricRequest;
import com.caption.server.modules.dictionary.dto.PeriodRequest;
import com.caption.server.modules.dictionary.entity.BusinessPeriod;
import com.caption.server.modules.dictionary.entity.FileCategory;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.service.DictionaryService;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 配置中心字典接口（指标 / 业务时期 / 文件类目）。 */
@RestController
@RequestMapping("/api/config")
public class DictionaryController {

    private final DictionaryService service;

    public DictionaryController(DictionaryService service) {
        this.service = service;
    }

    // ===== 指标 =====

    @GetMapping("/metrics")
    public Result<List<MetricDefinition>> listMetrics() {
        return Result.ok(service.listMetrics(UserContext.require()));
    }

    @PostMapping("/metrics")
    @RequireRole(Role.ADMIN)
    public Result<MetricDefinition> createMetric(@RequestBody MetricRequest req) {
        return Result.ok(service.createMetric(UserContext.require(), req));
    }

    @PutMapping("/metrics/{id}")
    @RequireRole(Role.ADMIN)
    public Result<MetricDefinition> updateMetric(@PathVariable Long id,
            @RequestBody MetricRequest req) {
        return Result.ok(service.updateMetric(UserContext.require(), id, req));
    }

    @DeleteMapping("/metrics/{id}")
    @RequireRole(Role.ADMIN)
    public Result<Void> deleteMetric(@PathVariable Long id) {
        service.deleteMetric(UserContext.require(), id);
        return Result.ok(null);
    }

    // ===== 业务时期 =====

    @GetMapping("/periods")
    public Result<List<BusinessPeriod>> listPeriods() {
        return Result.ok(service.listPeriods(UserContext.require()));
    }

    @PostMapping("/periods")
    @RequireRole(Role.ADMIN)
    public Result<BusinessPeriod> createPeriod(@RequestBody PeriodRequest req) {
        return Result.ok(service.createPeriod(UserContext.require(), req));
    }

    @PutMapping("/periods/{id}")
    @RequireRole(Role.ADMIN)
    public Result<BusinessPeriod> updatePeriod(@PathVariable Long id,
            @RequestBody PeriodRequest req) {
        return Result.ok(service.updatePeriod(UserContext.require(), id, req));
    }

    @DeleteMapping("/periods/{id}")
    @RequireRole(Role.ADMIN)
    public Result<Void> deletePeriod(@PathVariable Long id) {
        service.deletePeriod(UserContext.require(), id);
        return Result.ok(null);
    }

    // ===== 文件类目 =====

    @GetMapping("/categories")
    public Result<List<FileCategory>> listCategories() {
        return Result.ok(service.listCategories(UserContext.require()));
    }

    @PostMapping("/categories")
    @RequireRole(Role.ADMIN)
    public Result<FileCategory> createCategory(@RequestBody CategoryRequest req) {
        return Result.ok(service.createCategory(UserContext.require(), req));
    }

    @PutMapping("/categories/{id}")
    @RequireRole(Role.ADMIN)
    public Result<FileCategory> updateCategory(@PathVariable Long id,
            @RequestBody CategoryRequest req) {
        return Result.ok(service.updateCategory(UserContext.require(), id, req));
    }

    @DeleteMapping("/categories/{id}")
    @RequireRole(Role.ADMIN)
    public Result<Void> deleteCategory(@PathVariable Long id) {
        service.deleteCategory(UserContext.require(), id);
        return Result.ok(null);
    }
}
