package com.caption.server.modules.analysis.parse;

import com.caption.server.modules.analysis.prompt.AnalysisMode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.springframework.stereotype.Component;

@Component public class AnalysisResultParser {
 private final ObjectMapper mapper=new ObjectMapper();
 public JsonNode parse(AnalysisMode mode,String raw){
  if(mode==AnalysisMode.SANDBOX_RAW){return mapper.getNodeFactory().textNode(raw==null?"":raw);}
  try{
   String text=clean(raw);JsonNode n=mapper.readTree(text);if(n==null||!n.isObject())throw new AnalysisResultInvalidException(List.of("顶层必须为 JSON 对象"));
   List<String> errors=new ArrayList<>();
   switch(mode){case MULTI_PERIOD_COMPARE->validateCompare(n,errors);case CAPACITY_FORECAST->validateForecast(n,errors);default->validateAnalysis(n,errors,mode);}
   if(!errors.isEmpty())throw new AnalysisResultInvalidException(errors);return n;
  }catch(AnalysisResultInvalidException ex){throw ex;}catch(Exception ex){throw new AnalysisResultInvalidException(List.of("JSON 解析失败: "+ex.getMessage()));}
 }
 private String clean(String raw){String s=raw==null?"":raw.trim();String fence=Character.toString((char)96).repeat(3);int f=s.indexOf(fence);if(f>=0){int line=s.indexOf('\n',f);int end=s.indexOf(fence,line<0?f+3:line+1);if(line>=0&&end>line)s=s.substring(line+1,end).trim();}int a=s.indexOf('{'),b=s.lastIndexOf('}');return a>=0&&b>=a?s.substring(a,b+1):s;}
 private void validateAnalysis(JsonNode n,List<String> e,AnalysisMode mode){
  int score=n.path("healthScore").asInt(-1);if(!n.has("healthScore")||!n.get("healthScore").isNumber()||score<0||score>100)e.add("healthScore 必须为 0..100 数值");
  if(!List.of("healthy","warning","critical").contains(n.path("status").asText()))e.add("status 必须为 healthy|warning|critical");
  if(!n.path("headlineSummary").isTextual()||n.path("headlineSummary").asText().isBlank())e.add("headlineSummary 不能为空");
  if(!n.path("topBottlenecks").isArray()||n.path("topBottlenecks").size()>3)e.add("topBottlenecks 必须为数组且不超过3项");
  if(!n.path("extractedMetrics").isArray())e.add("extractedMetrics 必须为数组");else validateMetrics((com.fasterxml.jackson.databind.node.ArrayNode)n.get("extractedMetrics"),e);
  if(!n.path("markdownReport").isTextual())e.add("markdownReport 必须为字符串");
  if(mode==AnalysisMode.PERIOD_BASELINE&&!n.path("baselineMetrics").isObject())e.add("baselineMetrics 必须为对象");
 }
 private void validateMetrics(com.fasterxml.jackson.databind.node.ArrayNode arr,List<String> e){
  for(int i=0;i<arr.size();i++){JsonNode m=arr.get(i);String prefix="extractedMetrics["+i+"].";
   if(!m.path("code").isTextual()||m.path("code").asText().isBlank())e.add(prefix+"code 缺失");String status=m.path("status").asText();
   if(!List.of("healthy","warning","critical","missing").contains(status))e.add(prefix+"status 非法");double sat=m.path("saturationPct").asDouble(Double.NaN);if(Double.isNaN(sat))e.add(prefix+"saturationPct 缺失");
   if("missing".equals(status)){if(sat!=-1)e.add(prefix+"status=missing 时 saturationPct 必须为 -1");if(!"未在文本中检出".equals(m.path("extractedValue").asText()))e.add(prefix+"missing 指标 extractedValue 必须为 未在文本中检出");}
   else if(sat==-1)e.add(prefix+"非 missing 指标 saturationPct 不能为 -1");
   if(!Double.isNaN(sat)&&(sat>100||(sat<0&&sat!=-1))){((ObjectNode)m).put("evidenceNote",m.path("evidenceNote").asText("")+" [需人工复核]");}
  }
 }
 private void validateCompare(JsonNode n,List<String> e){if(!n.path("scalingEfficiencyNote").isTextual())e.add("scalingEfficiencyNote 缺失");if(!n.path("degradationSignals").isArray())e.add("degradationSignals 必须为数组");if(!n.path("markdownReport").isTextual())e.add("markdownReport 缺失");}
 private void validateForecast(JsonNode n,List<String> e){
  if(!n.path("predictedOverallScore").isNumber())e.add("predictedOverallScore 缺失");if(!List.of("healthy","warning","critical").contains(n.path("predictedStatus").asText()))e.add("predictedStatus 非法");
  if(!n.path("firstBottleneck").isObject())e.add("firstBottleneck 缺失");if(!n.path("forecastMetrics").isArray())e.add("forecastMetrics 必须为数组");
  if(!n.path("kneeCurvePoints").isArray()||n.path("kneeCurvePoints").size()<6)e.add("kneeCurvePoints 至少6个点");if(!n.path("playbook").isObject())e.add("playbook 缺失");
  Set<String> keys=new HashSet<>();if(n.path("scenarios").isArray())for(JsonNode x:n.path("scenarios"))keys.add(x.path("key").asText());if(!keys.containsAll(Set.of("optimistic","baseline","pessimistic")))e.add("scenarios 缺少乐观/基准/悲观情景");
  if(!n.path("assumptions").isArray()||n.path("assumptions").isEmpty())e.add("assumptions 不能为空");if(!List.of("high","medium","low").contains(n.path("confidence").asText()))e.add("confidence 非法");
 }
}
