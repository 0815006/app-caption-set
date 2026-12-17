package com.caption.server.modules.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import com.caption.server.modules.analysis.entity.*;
import com.caption.server.modules.analysis.mapper.*;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import com.caption.server.modules.ops.entity.*;
import com.caption.server.modules.ops.mapper.*;
import com.caption.server.modules.system.entity.*;
import com.caption.server.modules.system.mapper.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class AnalysisControllerTest {
 static MockWebServer core;
 @Autowired TestRestTemplate rest;@Autowired SysUserMapper users;@Autowired AuthService auth;
 @Autowired AnalysisReportMapper reports;@Autowired ReportMetricRowMapper rows;@Autowired CapacityLedgerEntryMapper ledger;
 @Autowired OpsFileMapper files;@Autowired OpsFileVersionMapper versions;@Autowired OpsBatchMapper batches;
 @Autowired ManagedSystemMapper systems;@Autowired SystemMetricBindingMapper bindings;
 @BeforeAll static void start()throws Exception{core=new MockWebServer();core.start();}
 @AfterAll static void stop()throws Exception{core.shutdown();}
 @DynamicPropertySource static void props(DynamicPropertyRegistry r){r.add("agent-core.base-url",()->core.url("/").toString());}
 @BeforeEach void setup()throws Exception{while(core.takeRequest(20,TimeUnit.MILLISECONDS)!=null){}
  ledger.delete(null);rows.delete(null);reports.delete(null);versions.delete(null);files.delete(null);batches.delete(null);bindings.delete(null);systems.delete(null);users.delete(null);
  SysUser u=new SysUser();u.setUsername("admin");u.setPasswordHash(auth.hashPassword("pw"));u.setDisplayName("admin");u.setTenantId("t-1");u.setRole("ADMIN");u.setEnabled(true);users.insert(u);}
 String login(){var r=rest.postForEntity("/api/auth/login",Map.of("username","admin","password","pw"),Map.class);return (String)((Map)((Map)r.getBody()).get("data")).get("token");}
 HttpHeaders h(String t){var h=new HttpHeaders();h.setBearerAuth(t);h.setContentType(MediaType.APPLICATION_JSON);return h;}
 ResponseEntity<Map> ex(String p,HttpMethod m,String t,Object b){return rest.exchange(p,m,new HttpEntity<>(b,h(t)),Map.class);}
 @Test void successfulRunArchivesAndDuplicateRunConflicts()throws Exception{
  String t=login();long sid=((Number)((Map)((Map)ex("/api/systems",HttpMethod.POST,t,Map.of("name","订单","code","ORDER")).getBody().get("data")).get("system")).get("id")).longValue();
  long bid=((Number)((Map)ex("/api/ops/batches",HttpMethod.POST,t,Map.of("systemId",sid,"title","b")).getBody().get("data")).get("id")).longValue();
  var paste=new HashMap<String,Object>();paste.put("fileName","host-"+System.nanoTime()+".log");paste.put("content","cpu=80%");long fid=((Number)((Map)ex("/api/ops/batches/"+bid+"/files",HttpMethod.POST,t,paste).getBody().get("data")).get("id")).longValue();
  String result="{\"healthScore\":91,\"status\":\"healthy\",\"headlineSummary\":\"运行平稳\",\"topBottlenecks\":[],\"extractedMetrics\":[{\"code\":\"OS_CPU_PEAK\",\"name\":\"CPU\",\"unit\":\"%\",\"extractedValue\":\"80%\",\"thresholdRule\":\">85%\",\"saturationPct\":80,\"status\":\"healthy\",\"evidenceNote\":\"cpu=80%\"}],\"markdownReport\":\"# 体检报告\"}";
  String data=new ObjectMapper().writeValueAsString(Map.of("session_id","s1","run_id","r1","seq_no","1","timestamp",1,"payload",Map.of("text",result)));
  String sse="event: message\ndata: "+data+"\n\nevent: done\ndata: {\"session_id\":\"s1\",\"run_id\":\"r1\",\"seq_no\":2,\"timestamp\":2,\"payload\":{}}\n\n";
  core.enqueue(new MockResponse().setHeader("Content-Type","application/json").setBody("{\"session_id\":\"s1\"}"));
  core.enqueue(new MockResponse().setHeader("Content-Type","text/event-stream").setBody(sse));
  ResponseEntity<String> run=rest.exchange("/api/analysis/files/"+fid+"/run",HttpMethod.POST,new HttpEntity<>(h(t)),String.class);
  assertThat(run.getStatusCode()).isEqualTo(HttpStatus.OK);assertThat(run.getBody()).contains("event: done").contains("reportId");
  assertThat(files.selectById(fid).getStatus()).isEqualTo("archived");assertThat(reports.selectCount(null)).isEqualTo(1);assertThat(ledger.selectCount(null)).isEqualTo(1);
  var dupHeaders=h(t);dupHeaders.setAccept(List.of(MediaType.TEXT_EVENT_STREAM,MediaType.APPLICATION_JSON));
  assertThat(rest.exchange("/api/analysis/files/"+fid+"/run",HttpMethod.POST,new HttpEntity<>(dupHeaders),String.class).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
 }
}
