package com.caption.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/** 登录成功、错误密码拒绝与无 Token 401 拦截测试（H2 MySQL 模式）。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private AuthService authService;

    @BeforeEach
    void seedUser() {
        userMapper.delete(null);
        SysUser user = new SysUser();
        user.setUsername("alice");
        user.setPasswordHash(authService.hashPassword("secret-pass"));
        user.setDisplayName("Alice");
        user.setTenantId("t-1");
        user.setRole("ARCHITECT");
        user.setEnabled(true);
        userMapper.insert(user);
    }

    @Test
    void loginSuccessReturnsTokenWithoutPasswordHash() {
        ResponseEntity<Map> resp = rest.postForEntity("/api/auth/login",
                Map.of("username", "alice", "password", "secret-pass"), Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map body = resp.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("code")).isEqualTo(0);
        Map data = (Map) body.get("data");
        assertThat(data.get("token")).asString().isNotBlank();
        assertThat(data.get("role")).isEqualTo("ARCHITECT");
        assertThat(data.toString()).doesNotContain("passwordHash").doesNotContain("secret-pass");
    }

    @Test
    void wrongPasswordRejected() {
        ResponseEntity<Map> resp = rest.postForEntity("/api/auth/login",
                Map.of("username", "alice", "password", "wrong"), Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(((Map) resp.getBody()).get("code")).isEqualTo(40100);
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() {
        ResponseEntity<Map> resp = rest.getForEntity("/api/auth/me", Map.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void meWithValidTokenReturnsCurrentUser() {
        ResponseEntity<Map> login = rest.postForEntity("/api/auth/login",
                Map.of("username", "alice", "password", "secret-pass"), Map.class);
        String token = (String) ((Map) login.getBody().get("data")).get("token");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        ResponseEntity<Map> me = rest.exchange("/api/auth/me", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map data = (Map) me.getBody().get("data");
        assertThat(data.get("username")).isEqualTo("alice");
        assertThat(data.get("tenantId")).isEqualTo("t-1");
        assertThat(data.get("role")).isEqualTo("ARCHITECT");
    }

    @Test
    void tamperedTokenRejected() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("YWJj.tampered-signature");
        ResponseEntity<Map> me = rest.exchange("/api/auth/me", HttpMethod.GET,
                new HttpEntity<>(headers), Map.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
