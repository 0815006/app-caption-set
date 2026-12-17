package com.caption.server.modules.analysis.client;

import com.caption.server.common.exception.BizException;
import com.caption.server.config.AgentCoreProperties;
import com.caption.server.modules.auth.UserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;

@Component public class CoreAgentClient {
 private final WebClient client;private final AgentCoreProperties props;private final ObjectMapper json;
 public CoreAgentClient(WebClient c,AgentCoreProperties p,ObjectMapper j){client=c;props=p;json=j;}
 private HttpHeaders headers(UserContext.CurrentUser u){HttpHeaders h=new HttpHeaders();h.set("X-Internal-Token",props.internalToken());h.set("X-User-Id",String.valueOf(u.userId()));h.set("X-Tenant-Id",u.tenantId());return h;}
 public String createSession(UserContext.CurrentUser user,String workspaceKey){
  try{String body=client.post().uri("/api/v1/sessions").headers(h->h.addAll(headers(user))).contentType(MediaType.APPLICATION_JSON).bodyValue(Map.of("workspace_key",workspaceKey==null?"":workspaceKey)).retrieve().bodyToMono(String.class).block();return json.readTree(body).path("session_id").asText();}catch(WebClientResponseException ex){throw upstream(ex);}catch(Exception ex){throw BizException.upstream("创建智能体会话失败: "+ex.getMessage());}
 }
 public Flux<AgentEvent> runStream(UserContext.CurrentUser user,String sessionId,String input){
  return client.post().uri("/api/v1/runs/stream").headers(h->h.addAll(headers(user))).contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_EVENT_STREAM)
   .bodyValue(Map.of("session_id",sessionId,"input",input)).retrieve().bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>(){})
   .mapNotNull(sse->{try{JsonNode n=json.readTree(sse.data());String type=sse.event()==null?n.path("type").asText("message"):sse.event();JsonNode payload=n.has("payload")?n.get("payload"):n;return new AgentEvent(type,payload,n.path("seq_no").asLong(0),n.path("run_id").asText(""),n.path("session_id").asText(sessionId),n.path("timestamp").asLong(System.currentTimeMillis()));}catch(Exception ex){return null;}})
   .onErrorMap(WebClientResponseException.class,this::upstream);
 }
 public void cancel(UserContext.CurrentUser user,String runId){try{client.post().uri("/api/v1/runs/{id}/cancel",runId).headers(h->h.addAll(headers(user))).contentType(MediaType.APPLICATION_JSON).bodyValue("{}").retrieve().toBodilessEntity().block();}catch(WebClientResponseException ex){throw upstream(ex);}}
 public String resume(UserContext.CurrentUser user,String runId,long afterSeqNo){try{return client.get().uri("/api/v1/runs/{id}/resume?after_seq_no={seq}",runId,afterSeqNo).headers(h->h.addAll(headers(user))).retrieve().bodyToMono(String.class).block();}catch(WebClientResponseException ex){throw upstream(ex);}}
 private BizException upstream(WebClientResponseException ex){return new BizException(com.caption.server.common.api.ErrorCode.UPSTREAM_ERROR,"智能体核心返回异常: HTTP "+ex.getStatusCode().value(),ex.getStatusCode().value()>=500?502:ex.getStatusCode().value());}
}
