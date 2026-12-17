package com.caption.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.RequireRole;
import com.caption.server.common.security.Role;
import com.caption.server.common.tenant.TenantGuard;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 角色权限 401/403/200 与租户守卫 404 测试。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({PermissionInterceptorTest.TestSecController.class,
        PermissionInterceptorTest.TestLeadController.class})
class PermissionInterceptorTest {

    @RestController
    @RequestMapping("/api/test-sec")
    static class TestSecController {

        @RequireRole(Role.ADMIN)
        @GetMapping("/admin-only")
        public Map<String, Object> adminOnly() {
            return Map.of("ok", true);
        }
    }

    @RestController
    @RequireRole(Role.LEAD)
    @RequestMapping("/api/test-lead")
    static class TestLeadController {

        @GetMapping("/ping")
        public Map<String, Object> ping() {
            return Map.of("ok", true);
        }
    }

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private AuthService authService;

    @BeforeEach
    void seedUsers() {
        userMapper.delete(null);
        insertUser("admin", "ADMIN", "t-1");
        insertUser("ops", "OPS_ENGINEER", "t-1");
        insertUser("lead", "LEAD", "t-1");
    }

    private void insertUser(String username, String role, String tenantId) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(authService.hashPassword("pass-" + username));
        user.setDisplayName(username);
        user.setTenantId(tenantId);
        user.setRole(role);
        user.setEnabled(true);
        userMapper.insert(user);
    }

    private String login(String username) {
        ResponseEntity<Map> resp = rest.postForEntity("/api/auth/login",
                Map.of("username", username, "password", "pass-" + username), Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return (String) ((Map) resp.getBody().get("data")).get("token");
    }

    private ResponseEntity<Map> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
    }

    @Test
    void adminCanAccessAdminOnlyEndpoint() {
        ResponseEntity<Map> resp = get("/api/test-sec/admin-only", login("admin"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void opsGets403OnAdminOnlyEndpoint() {
        ResponseEntity<Map> resp = get("/api/test-sec/admin-only", login("ops"));
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(resp.getBody().get("code")).isEqualTo(40300);
    }

    @Test
    void anonymousGets401() {
        ResponseEntity<Map> resp = get("/api/test-sec/admin-only", null);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void classLevelAnnotationIsEnforced() {
        assertThat(get("/api/test-lead/ping", login("lead")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(get("/api/test-lead/ping", login("ops")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void tenantGuardRejectsOtherTenantWith404() {
        UserContext.CurrentUser user = new UserContext.CurrentUser(
                1L, "t-1", "admin", Role.ADMIN);
        assertThatThrownBy(() -> TenantGuard.requireSameTenant("t-2", user))
                .isInstanceOf(BizException.class)
                .hasMessage("资源不存在");
        TenantGuard.requireSameTenant("t-1", user);
    }
}
