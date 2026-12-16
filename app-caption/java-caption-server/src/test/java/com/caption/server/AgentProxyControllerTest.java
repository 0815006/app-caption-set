package com.caption.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okio.Buffer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** MockWebServer 验证内部 Token/X-User-Id 注入、伪造头覆盖与 SSE 逐块透传。 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AgentProxyControllerTest {

    static MockWebServer coreServer;

    @LocalServerPort
    int port;

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private AuthService authService;

    private String token;
    private long userId;

    @BeforeAll
    static void startCore() throws Exception {
        coreServer = new MockWebServer();
        coreServer.start();
    }

    @AfterAll
    static void stopCore() throws Exception {
        coreServer.shutdown();
    }

    @DynamicPropertySource
    static void coreUrl(DynamicPropertyRegistry registry) {
        registry.add("agent-core.base-url", () -> coreServer.url("/").toString());
    }

    @BeforeEach
    void seedAndLogin() throws Exception {
        // 清空可能残留的上游请求，避免跨用例队列串扰
        while (coreServer.takeRequest(50, TimeUnit.MILLISECONDS) != null) {
            // drain
        }
        userMapper.delete(null);
        SysUser user = new SysUser();
        user.setUsername("bob");
        user.setPasswordHash(authService.hashPassword("pw"));
        user.setDisplayName("Bob");
        user.setTenantId("t-9");
        user.setEnabled(true);
        userMapper.insert(user);
        userId = user.getId();
        ResponseEntity<Map> login = rest.postForEntity("/api/auth/login",
                Map.of("username", "bob", "password", "pw"), Map.class);
        token = (String) ((Map) login.getBody().get("data")).get("token");
    }

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    @Test
    void sessionProxyInjectsInternalTokenAndUserIdAndPersistsRef() throws Exception {
        coreServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("{\"session_id\":\"sess_abc\",\"user_id\":\"" + userId
                        + "\",\"tenant_id\":\"t-9\",\"runtime_mode\":\"server\","
                        + "\"workspace_key\":\"\",\"created_at\":1700000000000}"));
        HttpHeaders headers = authHeaders();
        // 前端伪造归属头必须被覆盖
        headers.set("X-User-Id", "999");
        headers.set("X-Internal-Token", "forged");
        ResponseEntity<String> resp = rest.exchange("/api/agent/sessions", HttpMethod.POST,
                new HttpEntity<>("{}", headers), String.class);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).contains("sess_abc");
        RecordedRequest recorded = coreServer.takeRequest(5, TimeUnit.SECONDS);
        assertThat(recorded).isNotNull();
        assertThat(recorded.getPath()).isEqualTo("/api/v1/sessions");
        assertThat(recorded.getHeader("X-Internal-Token")).isEqualTo("test-internal-token");
        assertThat(recorded.getHeader("X-User-Id")).isEqualTo(String.valueOf(userId));
        assertThat(recorded.getHeader("X-Tenant-Id")).isEqualTo("t-9");
        // 会话引用已落库
        ResponseEntity<Map> list = rest.exchange("/api/agent/sessions", HttpMethod.GET,
                new HttpEntity<>(authHeaders()), Map.class);
        assertThat(list.getBody().toString()).contains("sess_abc");
    }

    @Test
    void sseStreamIsForwardedChunkByChunkWithoutBuffering() throws Exception {
        String chunk1 = "event: thinking\ndata: {\"session_id\":\"s\",\"run_id\":\"r\","
                + "\"seq_no\":1,\"timestamp\":1700000000000,\"payload\":{}}\n\n";
        String chunk2 = "event: message\ndata: {\"session_id\":\"s\",\"run_id\":\"r\","
                + "\"seq_no\":2,\"timestamp\":1700000000001,\"payload\":{\"text\":\"hi\"}}\n\n";
        Buffer body = new Buffer().writeUtf8(chunk1).writeUtf8(chunk2);
        coreServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody(body)
                .throttleBody(chunk1.getBytes(StandardCharsets.UTF_8).length, 500,
                        TimeUnit.MILLISECONDS));

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/agent/runs/stream"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"session_id\":\"s\",\"input\":\"hi\"}"))
                .build();
        HttpResponse<java.io.InputStream> response =
                client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .contains("text/event-stream");
        assertThat(response.headers().firstValue("X-Accel-Buffering").orElse(""))
                .isEqualTo("no");
        assertThat(response.headers().firstValue("Cache-Control").orElse(""))
                .contains("no-cache");

        List<String> eventLines = new ArrayList<>();
        List<Long> arrivalMs = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("event: ")) {
                    eventLines.add(line);
                    arrivalMs.add(System.currentTimeMillis());
                }
            }
        }
        assertThat(eventLines).containsExactly("event: thinking", "event: message");
        // 上游按 500ms 分块推送：若代理攒包，两条事件几乎同时到达（<50ms）；
        // 逐块转发则间隔接近 500ms，留调度抖动余量断言 >=250ms
        assertThat(arrivalMs.get(1) - arrivalMs.get(0)).isGreaterThanOrEqualTo(250L);

        RecordedRequest recorded = coreServer.takeRequest(5, TimeUnit.SECONDS);
        assertThat(recorded.getPath()).isEqualTo("/api/v1/runs/stream");
        assertThat(recorded.getHeader("X-Internal-Token")).isEqualTo("test-internal-token");
        assertThat(recorded.getHeader("X-User-Id")).isEqualTo(String.valueOf(userId));
    }

    @Test
    void cancelProxyForwardsAndAudits() throws Exception {
        coreServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("{\"run_id\":\"run_1\",\"status\":\"cancelled\"}"));
        ResponseEntity<String> resp = rest.exchange("/api/agent/runs/run_1/cancel",
                HttpMethod.POST, new HttpEntity<>("{}", authHeaders()), String.class);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).contains("cancelled");
        RecordedRequest recorded = coreServer.takeRequest(5, TimeUnit.SECONDS);
        assertThat(recorded.getPath()).isEqualTo("/api/v1/runs/run_1/cancel");
        assertThat(recorded.getHeader("X-User-Id")).isEqualTo(String.valueOf(userId));
    }

    @Test
    void resumeProxyPassesAfterSeqNo() throws Exception {
        coreServer.enqueue(new MockResponse()
                .setHeader("Content-Type", "application/json")
                .setBody("{\"run_id\":\"run_1\",\"status\":\"completed\",\"events\":[]}"));
        ResponseEntity<String> resp = rest.exchange(
                "/api/agent/runs/run_1/resume?afterSeqNo=5", HttpMethod.GET,
                new HttpEntity<>(authHeaders()), String.class);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        RecordedRequest recorded = coreServer.takeRequest(5, TimeUnit.SECONDS);
        assertThat(recorded.getPath()).isEqualTo("/api/v1/runs/run_1/resume?after_seq_no=5");
    }

    @Test
    void unauthenticatedProxyAccessRejected() {
        ResponseEntity<String> resp = rest.exchange("/api/agent/sessions", HttpMethod.POST,
                new HttpEntity<>("{}"), String.class);
        assertThat(resp.getStatusCode().value()).isEqualTo(401);
    }
}
