package com.caption.server.modules.analysis.service;

import com.caption.server.modules.analysis.client.*;
import com.caption.server.modules.analysis.parse.*;
import com.caption.server.modules.analysis.prompt.*;
import com.caption.server.modules.auth.UserContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.springframework.stereotype.Service;

@Service public class AgentRunExecutor {
 private final CoreAgentClient core;private final PromptAssembler prompts;private final AnalysisResultParser parser;private final ObjectMapper json;
 public AgentRunExecutor(CoreAgentClient c,PromptAssembler p,AnalysisResultParser a,ObjectMapper j){core=c;prompts=p;parser=a;json=j;}
 public void cancel(UserContext.CurrentUser user,String runId){core.cancel(user,runId);}
 public RunOutcome execute(AnalysisTaskSpec spec,AnalysisSseSink sink){return execute(spec,sink,()->false);}
 public RunOutcome execute(AnalysisTaskSpec spec,AnalysisSseSink sink,BooleanSupplier cancelled){
  String sessionId=null,runId="";boolean usageAvailable=false;int promptTokens=0,completionTokens=0;String modelName="";
  try{
   sessionId=core.createSession(spec.getUser(),spec.workspaceKey());String input=prompts.build(spec);AnalysisResultInvalidException lastInvalid=null;
   for(int attempt=0;attempt<=2&&!cancelled.getAsBoolean();attempt++){
    List<AgentEvent> events=null;
    try{events=core.runStream(spec.getUser(),sessionId,input).takeUntil(e->cancelled.getAsBoolean()).doOnNext(e->{if(sink!=null)sink.onEvent(e);}).collectList().block();}
    catch(Exception ex){if(cancelled.getAsBoolean())return cancelledOutcome(sessionId,runId,usageAvailable,promptTokens,completionTokens,modelName);throw ex;}
    if(cancelled.getAsBoolean())return cancelledOutcome(sessionId,runId,usageAvailable,promptTokens,completionTokens,modelName);
    if(events==null)events=List.of();StringBuilder text=new StringBuilder();String err=null;
    for(AgentEvent e:events){if(!e.runId().isBlank())runId=e.runId();if("message".equals(e.eventType())){String t=e.payload().path("text").asText("");if(t.isEmpty())t=e.payload().path("content").asText("");if(!t.isEmpty())text.append(t);}if("error".equals(e.eventType()))err=e.payload().path("message").asText("智能体执行失败");if("done".equals(e.eventType())&&e.payload().path("usage").isObject()){JsonNode u=e.payload().path("usage");usageAvailable=true;promptTokens=u.path("prompt_tokens").asInt(0);completionTokens=u.path("completion_tokens").asInt(0);modelName=u.path("model").asText("");}}
    if(err!=null)return outcome(false,null,sessionId,runId,"UPSTREAM_ERROR",err,usageAvailable,promptTokens,completionTokens,modelName);
    try{JsonNode parsed=parser.parse(spec.getMode(),text.toString());return outcome(true,json.writeValueAsString(parsed),sessionId,runId,null,null,usageAvailable,promptTokens,completionTokens,modelName);}
    catch(AnalysisResultInvalidException ex){lastInvalid=ex;if(attempt<2)input="上一次输出不满足约束："+String.join("；",ex.getErrors())+"。请只返回修正后的完整 JSON，不要输出其它内容。";}
   }
   if(cancelled.getAsBoolean())return cancelledOutcome(sessionId,runId,usageAvailable,promptTokens,completionTokens,modelName);
   return outcome(false,null,sessionId,runId,"ANALYSIS_OUTPUT_INVALID",lastInvalid==null?"输出不合规":String.join("；",lastInvalid.getErrors()),usageAvailable,promptTokens,completionTokens,modelName);
  }catch(Exception ex){return outcome(false,null,sessionId,runId,"UPSTREAM_ERROR",ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage(),usageAvailable,promptTokens,completionTokens,modelName);}
 }
 private RunOutcome cancelledOutcome(String sid,String rid,boolean ua,int pt,int ct,String model){return new RunOutcome(false,null,sid,rid,"CANCELLED","分析已取消",ua,pt,ct,model);}
 private RunOutcome outcome(boolean ok,String result,String sid,String rid,String code,String msg,boolean ua,int pt,int ct,String model){return new RunOutcome(ok,result,sid,rid,code,msg,ua,pt,ct,model);}
}
