package com.caption.server.modules.analysis.controller;

import com.caption.server.common.exception.BizException;
import com.caption.server.common.security.*;
import com.caption.server.modules.analysis.prompt.*;
import com.caption.server.modules.analysis.service.*;
import com.caption.server.modules.auth.UserContext;
import com.caption.server.modules.dictionary.entity.SkillDefinition;
import com.caption.server.modules.dictionary.mapper.SkillDefinitionMapper;
import com.caption.server.modules.system.entity.ManagedSystem;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController @RequestMapping("/api/config/skills") public class SkillSandboxController {
 private final AgentRunExecutor executor;private final SkillDefinitionMapper skills;private final ObjectMapper json;
 public SkillSandboxController(AgentRunExecutor e,SkillDefinitionMapper s,ObjectMapper j){executor=e;skills=s;json=j;}
 @PostMapping(value="/{skillId}/sandbox",produces={MediaType.TEXT_EVENT_STREAM_VALUE,MediaType.APPLICATION_JSON_VALUE})
 @RequireRole(Role.ADMIN)
 public ResponseEntity<StreamingResponseBody> sandbox(@PathVariable Long skillId,@RequestBody Map<String,String> body){
  var u=UserContext.require();SkillDefinition skill=skills.selectById(skillId);if(skill==null||!(skill.getTenantId().isEmpty()||u.tenantId().equals(skill.getTenantId())))throw BizException.notFound("Skill 不存在");
  ManagedSystem dummy=new ManagedSystem();dummy.setCode("sandbox");dummy.setName("沙箱");dummy.setTier("P1");
  var spec=AnalysisTaskSpec.builder().mode(AnalysisMode.SANDBOX_RAW).user(u).system(dummy).skill(skill).testText(body.getOrDefault("text","")).build();
  StreamingResponseBody out=stream->executor.execute(spec,e->{try{ObjectNode n=json.createObjectNode();n.put("session_id",e.sessionId());n.put("run_id",e.runId());n.put("seq_no",e.seqNo());n.put("timestamp",e.timestamp());n.set("payload",e.payload());stream.write(("event: "+e.eventType()+"\ndata: "+json.writeValueAsString(n)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));stream.flush();}catch(Exception ex){throw new RuntimeException(ex);}});
  return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).header("X-Accel-Buffering","no").body(out);
 }
}
