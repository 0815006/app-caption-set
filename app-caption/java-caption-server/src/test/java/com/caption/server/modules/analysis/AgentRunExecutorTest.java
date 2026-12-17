package com.caption.server.modules.analysis;
import static org.assertj.core.api.Assertions.assertThat;
import com.caption.server.config.AgentCoreProperties;import com.caption.server.modules.analysis.client.*;import com.caption.server.modules.analysis.parse.AnalysisResultParser;import com.caption.server.modules.analysis.prompt.*;import com.caption.server.modules.analysis.service.*;import com.caption.server.modules.auth.UserContext;import com.caption.server.modules.dictionary.skill.service.SkillTemplateRenderer;import com.caption.server.modules.system.entity.ManagedSystem;import com.fasterxml.jackson.databind.ObjectMapper;import okhttp3.mockwebserver.*;import org.junit.jupiter.api.Test;import org.springframework.web.reactive.function.client.WebClient;
class AgentRunExecutorTest{
 private String valid="{\"healthScore\":90,\"status\":\"healthy\",\"headlineSummary\":\"ok\",\"topBottlenecks\":[],\"extractedMetrics\":[],\"markdownReport\":\"# ok\"}";
 private String sse(String text){return "event: message\ndata: {\"session_id\":\"s\",\"run_id\":\"r\",\"seq_no\":1,\"timestamp\":1,\"payload\":{\"text\":"+new ObjectMapper().valueToTree(text)+"}}\n\nevent: done\ndata: {\"session_id\":\"s\",\"run_id\":\"r\",\"seq_no\":2,\"timestamp\":2,\"payload\":{}}\n\n";}
 @Test void retriesInvalidOutputOnceAndForwardsEvents()throws Exception{
  MockWebServer s=new MockWebServer();s.start();try{s.enqueue(new MockResponse().setHeader("Content-Type","application/json").setBody("{\"session_id\":\"sess\"}"));s.enqueue(new MockResponse().setHeader("Content-Type","text/event-stream").setBody(sse("bad")));s.enqueue(new MockResponse().setHeader("Content-Type","text/event-stream").setBody(sse(valid)));
   var client=new CoreAgentClient(WebClient.builder().baseUrl(s.url("/").toString()).build(),new AgentCoreProperties(s.url("/").toString(),"tok",1000,5000),new ObjectMapper());var ex=new AgentRunExecutor(client,new PromptAssembler(new SkillTemplateRenderer()),new AnalysisResultParser(),new ObjectMapper());
   ManagedSystem sys=new ManagedSystem();sys.setId(1L);sys.setName("S");sys.setCode("S");sys.setTier("P1");
   var spec=AnalysisTaskSpec.builder().mode(AnalysisMode.SINGLE_FILE).user(new UserContext.CurrentUser(1L,"t","u",com.caption.server.common.security.Role.ADMIN)).system(sys).build();java.util.List<AgentEvent> events=new java.util.ArrayList<>();
   var out=ex.execute(spec,events::add);assertThat(out.success()).isTrue();assertThat(out.resultJson()).contains("healthScore");assertThat(events).anyMatch(e->"message".equals(e.eventType()));
  }finally{s.shutdown();}
 }
}
