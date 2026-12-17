package com.caption.server.modules.ops;

import static org.assertj.core.api.Assertions.assertThat;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.auth.entity.SysUser;
import com.caption.server.modules.auth.mapper.SysUserMapper;
import com.caption.server.modules.auth.service.AuthService;
import com.caption.server.modules.ops.entity.*;
import com.caption.server.modules.ops.mapper.*;
import com.caption.server.modules.ops.storage.FileStorageService;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.caption.server.modules.system.mapper.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OpsFileControllerTest {
 @Autowired TestRestTemplate rest;@Autowired SysUserMapper users;@Autowired AuthService auth;
 @Autowired OpsBatchMapper batches;@Autowired OpsFileMapper files;@Autowired OpsFileVersionMapper versions;
 @Autowired SystemMetricBindingMapper bindings;@Autowired ManagedSystemMapper systems;
 @Autowired FileStorageService storage;@Autowired CaptionFileProperties props;
 @BeforeEach void setup(){versions.delete(null);files.delete(null);batches.delete(null);bindings.delete(null);systems.delete(null);users.delete(null);
  for(var x:List.of("admin:ADMIN:t-1","other:OPS_ENGINEER:t-2")){var a=x.split(":");SysUser u=new SysUser();u.setUsername(a[0]);u.setPasswordHash(auth.hashPassword("pw"));u.setDisplayName(a[0]);u.setRole(a[1]);u.setTenantId(a[2]);u.setEnabled(true);users.insert(u);}}
 String login(String n){var r=rest.postForEntity("/api/auth/login",Map.of("username",n,"password","pw"),Map.class);return (String)((Map)((Map)r.getBody()).get("data")).get("token");}
 HttpHeaders h(String t){var h=new HttpHeaders();h.setBearerAuth(t);h.setContentType(MediaType.APPLICATION_JSON);return h;}
 ResponseEntity<Map> ex(String p,HttpMethod m,String t,Object b){return rest.exchange(p,m,new HttpEntity<>(b,h(t)),Map.class);}
 @Test void pasteEditVersionsDeleteAndTenantIsolation(){
  String t=login("admin");
  var sys=ex("/api/systems",HttpMethod.POST,t,Map.of("name","订单","code","ORDER"));long sid=((Number)((Map)((Map)sys.getBody().get("data")).get("system")).get("id")).longValue();
  var batch=ex("/api/ops/batches",HttpMethod.POST,t,Map.of("systemId",sid,"title","月末批次"));long bid=((Number)((Map)batch.getBody().get("data")).get("id")).longValue();
  Map<String,Object> body=new HashMap<>();body.put("fileName","host.log");body.put("content","cpu=85%");body.put("remark","初版");
  var created=ex("/api/ops/batches/"+bid+"/files",HttpMethod.POST,t,body);assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
  Map<String,Object> f=(Map<String,Object>)created.getBody().get("data");long fid=((Number)f.get("id")).longValue();
  assertThat((String)f.get("storagePath")).startsWith("uploads/t-1/ORDER/"+bid+"/").contains("_v1_host.log");
  assertThat(storage.resolveSafe((String)f.get("storagePath"))).exists();
  assertThat(ex("/api/ops/files/"+fid+"/content",HttpMethod.GET,t,null).getBody().get("data")).isEqualTo("cpu=85%");
  var edited=ex("/api/ops/files/"+fid,HttpMethod.PUT,t,Map.of("content","cpu=90%","remark","修订"));assertThat(((Map)edited.getBody().get("data")).get("version")).isEqualTo(2);
  List<?> vs=(List<?>)ex("/api/ops/files/"+fid+"/versions",HttpMethod.GET,t,null).getBody().get("data");assertThat(vs).hasSize(2);
  var list=ex("/api/ops/batches/"+bid+"/files",HttpMethod.GET,t,null);assertThat(((Map)list.getBody().get("data")).get("totalCount")).isEqualTo(1);
  assertThat(ex("/api/ops/files/"+fid,HttpMethod.GET,login("other"),null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  assertThat(ex("/api/ops/files/"+fid+"/parse",HttpMethod.POST,t,null).getStatusCode()).isEqualTo(HttpStatus.NOT_IMPLEMENTED);
  assertThat(ex("/api/ops/files/"+fid,HttpMethod.DELETE,t,null).getStatusCode()).isEqualTo(HttpStatus.OK);
  assertThat(files.selectById(fid).getDeleted()).isTrue();
  assertThat(props.getRoot().resolve("backups")).isDirectoryContaining(p->p.getFileName().toString().endsWith("host.log"));
 }
 @Test void multipartUploadRejectsUnsupportedExtension(){
  String t=login("admin");var sys=ex("/api/systems",HttpMethod.POST,t,Map.of("name","S","code","SYS"));long sid=((Number)((Map)((Map)sys.getBody().get("data")).get("system")).get("id")).longValue();
  long bid=((Number)((Map)ex("/api/ops/batches",HttpMethod.POST,t,Map.of("systemId",sid,"title","b")).getBody().get("data")).get("id")).longValue();
  LinkedMultiValueMap<String,Object> form=new LinkedMultiValueMap<>();form.add("file",new ByteArrayResource("bad".getBytes(StandardCharsets.UTF_8)){@Override public String getFilename(){return "x.exe";}});
  var h=new HttpHeaders();h.setBearerAuth(t);h.setContentType(MediaType.MULTIPART_FORM_DATA);
  assertThat(rest.exchange("/api/ops/batches/"+bid+"/files",HttpMethod.POST,new HttpEntity<>(form,h),Map.class).getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
 }
}
