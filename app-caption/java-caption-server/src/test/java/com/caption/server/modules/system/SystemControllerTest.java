package com.caption.server.modules.system;

import static org.assertj.core.api.Assertions.assertThat;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.mapper.MetricDefinitionMapper;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.entity.SystemMetricBinding;
import com.caption.server.modules.system.mapper.ManagedSystemMapper;
import com.caption.server.modules.system.mapper.SystemMetricBindingMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SystemControllerTest {
 @Autowired TestRestTemplate rest; @Autowired SysUserMapper users; @Autowired AuthService auth;
 @Autowired ManagedSystemMapper systems; @Autowired SystemMetricBindingMapper bindings; @Autowired MetricDefinitionMapper metrics;
 @BeforeEach void setup(){
  bindings.delete(null);systems.delete(null);users.delete(null);
  metrics.delete(new LambdaQueryWrapper<MetricDefinition>().eq(MetricDefinition::getTenantId,"t-1"));
  for(var x:List.of("admin:ADMIN:t-1","ops:OPS_ENGINEER:t-1","other:OPS_ENGINEER:t-2")){var a=x.split(":");SysUser u=new SysUser();u.setUsername(a[0]);u.setPasswordHash(auth.hashPassword("pw"));u.setDisplayName(a[0]);u.setRole(a[1]);u.setTenantId(a[2]);u.setEnabled(true);users.insert(u);}
 }
 String login(String u){var r=rest.postForEntity("/api/auth/login",Map.of("username",u,"password","pw"),Map.class);return (String)((Map)((Map)r.getBody()).get("data")).get("token");}
 HttpHeaders h(String t){var h=new HttpHeaders();h.setBearerAuth(t);h.setContentType(MediaType.APPLICATION_JSON);return h;}
 ResponseEntity<Map> ex(String p,HttpMethod m,String t,Object b){return rest.exchange(p,m,new HttpEntity<>(b,h(t)),Map.class);}
 @Test void createBindAndCrossTenantIsolation(){
  String admin=login("admin");
  Map<String,Object> body=Map.of("name","订单","code","ORDER","tier","P1");
  var created=ex("/api/systems",HttpMethod.POST,admin,body);assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
  long id=((Number)((Map)((Map)created.getBody().get("data")).get("system")).get("id")).longValue();
  assertThat(ex("/api/systems",HttpMethod.POST,admin,body).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  MetricDefinition custom=new MetricDefinition();custom.setTenantId("t-1");custom.setCode("CUSTOM_X");custom.setName("X");custom.setDimension("自定义");custom.setUnit("ms");custom.setWarnThreshold(">1");custom.setCritThreshold(">2");custom.setWeight(1);custom.setIsMandatory(false);custom.setPromptHint("");custom.setSortOrder(99);custom.setEnabled(true);metrics.insert(custom);
  var bound=ex("/api/systems/"+id+"/metrics",HttpMethod.PUT,admin,Map.of("customMetricIds",List.of(custom.getId())));
  List<Map<String,Object>> ms=(List<Map<String,Object>>)((Map)bound.getBody().get("data")).get("metrics");
  assertThat(ms).hasSize(24).anyMatch(m->"CUSTOM_X".equals(m.get("code")));
  assertThat(ex("/api/systems/"+id,HttpMethod.GET,login("other"),null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
 }
}
