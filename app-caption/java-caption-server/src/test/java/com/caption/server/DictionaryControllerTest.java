package com.caption.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import com.caption.server.modules.dictionary.entity.BusinessPeriod;
import com.caption.server.modules.dictionary.entity.FileCategory;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.mapper.BusinessPeriodMapper;
import com.caption.server.modules.dictionary.mapper.FileCategoryMapper;
import com.caption.server.modules.dictionary.mapper.MetricDefinitionMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/** 配置中心字典接口：权限、唯一性、必选指标保护与租户覆盖。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DictionaryControllerTest {

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private SysUserMapper userMapper;
    @Autowired
    private AuthService authService;
    @Autowired
    private MetricDefinitionMapper metricMapper;
    @Autowired
    private BusinessPeriodMapper periodMapper;
    @Autowired
    private FileCategoryMapper categoryMapper;

    @BeforeEach
    void setUp() {
        userMapper.delete(null);
        metricMapper.delete(new LambdaQueryWrapper<MetricDefinition>()
                .eq(MetricDefinition::getTenantId, "t-1"));
        periodMapper.delete(new LambdaQueryWrapper<BusinessPeriod>()
                .eq(BusinessPeriod::getTenantId, "t-1"));
        categoryMapper.delete(new LambdaQueryWrapper<FileCategory>()
                .eq(FileCategory::getTenantId, "t-1"));
        insertUser("admin", "ADMIN");
        insertUser("ops", "OPS_ENGINEER");
    }

    private void insertUser(String username, String role) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(authService.hashPassword("pass-" + username));
        user.setDisplayName(username);
        user.setTenantId("t-1");
        user.setRole(role);
        user.setEnabled(true);
        userMapper.insert(user);
    }

    private String login(String username) {
        ResponseEntity<Map> resp = rest.postForEntity("/api/auth/login",
                Map.of("username", username, "password", "pass-" + username), Map.class);
        return (String) ((Map) resp.getBody().get("data")).get("token");
    }

    private HttpHeaders headers(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private ResponseEntity<Map> exchange(String path, HttpMethod method, String token,
            Object body) {
        return rest.exchange(path, method, new HttpEntity<>(body, headers(token)), Map.class);
    }

    private Map<String, Object> metricBody(String code, String name) {
        Map<String, Object> body = new HashMap<>();
        body.put("code", code);
        body.put("name", name);
        body.put("dimension", "中间件");
        body.put("unit", "%");
        body.put("warnThreshold", "> 70%");
        body.put("critThreshold", "> 85%");
        body.put("weight", 6);
        body.put("isMandatory", false);
        body.put("promptHint", "custom hint");
        body.put("sortOrder", 50);
        body.put("enabled", true);
        return body;
    }

    @Test
    void adminCreatesCustomMetricAndListVisible() {
        String token = login("admin");
        ResponseEntity<Map> created = exchange("/api/config/metrics", HttpMethod.POST, token,
                metricBody("CUSTOM_REDIS_LAT", "Redis 延迟"));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<Map> list = exchange("/api/config/metrics", HttpMethod.GET, token, null);
        List<Map<String, Object>> data = (List<Map<String, Object>>) list.getBody().get("data");
        assertThat(data).hasSize(24);
        assertThat(data).anyMatch(m -> "CUSTOM_REDIS_LAT".equals(m.get("code")));
        assertThat(data).anyMatch(m -> "OS_CPU_PEAK".equals(m.get("code")));
    }

    @Test
    void opsCannotCreateMetric() {
        ResponseEntity<Map> resp = exchange("/api/config/metrics", HttpMethod.POST, login("ops"),
                metricBody("CUSTOM_X", "X"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void duplicateCodeReturns409() {
        String token = login("admin");
        exchange("/api/config/metrics", HttpMethod.POST, token, metricBody("CUSTOM_DUP", "Dup"));
        ResponseEntity<Map> resp = exchange("/api/config/metrics", HttpMethod.POST, token,
                metricBody("CUSTOM_DUP", "Dup2"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteMandatoryMetricReturns409() {
        String token = login("admin");
        MetricDefinition cpu = metricMapper.selectOne(new LambdaQueryWrapper<MetricDefinition>()
                .eq(MetricDefinition::getCode, "OS_CPU_PEAK")
                .eq(MetricDefinition::getTenantId, ""));
        ResponseEntity<Map> resp = exchange("/api/config/metrics/" + cpu.getId(),
                HttpMethod.DELETE, token, null);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(metricMapper.selectById(cpu.getId())).isNotNull();
    }

    @Test
    void updateMandatoryMetricThresholdCreatesTenantOverride() {
        String token = login("admin");
        MetricDefinition cpu = metricMapper.selectOne(new LambdaQueryWrapper<MetricDefinition>()
                .eq(MetricDefinition::getCode, "OS_CPU_PEAK")
                .eq(MetricDefinition::getTenantId, ""));
        Map<String, Object> body = metricBody("OS_CPU_PEAK", "CPU 峰值使用率");
        body.put("warnThreshold", "> 60%");
        ResponseEntity<Map> resp = exchange("/api/config/metrics/" + cpu.getId(),
                HttpMethod.PUT, token, body);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map<String, Object>> list = (List<Map<String, Object>>) exchange(
                "/api/config/metrics", HttpMethod.GET, token, null).getBody().get("data");
        assertThat(list).filteredOn(m -> "OS_CPU_PEAK".equals(m.get("code"))).hasSize(1)
                .first().extracting(m -> m.get("warnThreshold")).isEqualTo("> 60%");
    }

    @Test
    void categoryWithMissingSkillRejected() {
        String token = login("admin");
        Map<String, Object> body = new HashMap<>();
        body.put("code", "CAT_BAD");
        body.put("name", "坏类目");
        body.put("boundSkillId", 999999);
        ResponseEntity<Map> resp = exchange("/api/config/categories", HttpMethod.POST, token, body);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void periodCrudWorks() {
        String token = login("admin");
        Map<String, Object> body = new HashMap<>();
        body.put("code", "CUSTOM_PEAK");
        body.put("name", "自定义高峰");
        body.put("importance", "重点");
        body.put("defaultMultiplier", 1.5);
        body.put("sortOrder", 20);
        body.put("enabled", true);
        ResponseEntity<Map> created = exchange("/api/config/periods", HttpMethod.POST, token, body);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        Long id = ((Number) ((Map) created.getBody().get("data")).get("id")).longValue();
        body.put("name", "自定义高峰2");
        ResponseEntity<Map> updated = exchange("/api/config/periods/" + id, HttpMethod.PUT, token,
                body);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        ResponseEntity<Map> deleted = exchange("/api/config/periods/" + id, HttpMethod.DELETE,
                token, null);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
