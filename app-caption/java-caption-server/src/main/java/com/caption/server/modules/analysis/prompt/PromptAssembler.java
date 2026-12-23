package com.caption.server.modules.analysis.prompt;

import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.dictionary.skill.service.SkillTemplateRenderer;
import java.util.*;
import org.springframework.stereotype.Component;

@Component public class PromptAssembler {
 private final SkillTemplateRenderer renderer;public PromptAssembler(SkillTemplateRenderer r){renderer=r;}
 public String build(AnalysisTaskSpec s){
  Map<String,String> vars=new LinkedHashMap<>();vars.put("role",s.getSkill()==null?"容量专家":s.getSkill().getRole());
  vars.put("system_name",s.getSystem()==null?"测试系统":s.getSystem().getName());vars.put("system_tier",s.getSystem()==null?"P1":s.getSystem().getTier());
  vars.put("period_tag",nvl(s.getPeriodName(),"未指定时期"));vars.put("file_category",nvl(s.getCategoryName(),"未知类目"));
  vars.put("architecture_context",s.getSystem()==null?"":nvl(s.getSystem().getArchitecture(),""));vars.put("mandatory_metrics",metrics(s,true));vars.put("custom_metrics",metrics(s,false));
  String base=renderer.render(s.getSkill()==null?defaultTemplate(s.getMode()):s.getSkill().getTemplate(),vars);
  StringBuilder p=new StringBuilder(base).append("\n\n");
  if(s.getFile()!=null)p.append("文件已存储在容量业务后台，file_id=").append(s.getFile().getId())
    .append("。请调用 http_business_tool(endpoint_key=\"caption_file_content\", payload_json=\"{\\\"file_id\\\":")
    .append(s.getFile().getId()).append(",\\\"offset\\\":0}\") 获取文件正文；若返回 truncated=true，请按 nextOffset 继续读取，直到完成分析所需证据。不得猜测文件正文。\n");
  if(s.getExtraContext()!=null&&!s.getExtraContext().isBlank())p.append("上下文数据：\n").append(s.getExtraContext()).append("\n");
  if(s.getTestText()!=null)p.append("测试文本：\n").append(s.getTestText()).append("\n");
  p.append(schema(s.getMode()));
  p.append("\n未在文本中检出的指标必须 status=missing、extractedValue=未在文本中检出、saturationPct=-1；禁止编造数值，每条非 missing 指标必须给出 evidenceNote。只输出合法 JSON。");
  return p.toString();
 }
 private String metrics(AnalysisTaskSpec s,boolean mandatory){if(s.getMetrics()==null)return "";return s.getMetrics().stream().filter(m->Boolean.TRUE.equals(m.getIsMandatory())==mandatory).map(m->"- "+m.getCode()+" "+m.getName()+"（"+m.getUnit()+"；预警 "+m.getWarnThreshold()+"；严重 "+m.getCritThreshold()+"）").reduce("",(a,b)->a+b+"\n");}
 private String schema(AnalysisMode mode){return switch(mode){
  case MULTI_PERIOD_COMPARE -> "输出字段：scalingEfficiencyNote, degradationSignals[{component,tpsGrowthFactor,resourceGrowthFactor,diagnosis,severity}], markdownReport。";
  case CAPACITY_FORECAST -> "输出字段：predictedOverallScore(0-100), predictedStatus(healthy|warning|critical), firstBottleneck{}, forecastMetrics[], kneeCurvePoints[](至少6点), playbook{}, scenarios(optimistic|baseline|pessimistic), assumptions[], confidence(high|medium|low), markdownReport。";
  case SANDBOX_RAW -> "返回模型原始结果。";
  default -> "输出字段：healthScore(0-100), status(healthy|warning|critical), headlineSummary, topBottlenecks(最多3项), extractedMetrics[{code,name,unit,extractedValue,thresholdRule,saturationPct,status,evidenceNote,sortOrder}], markdownReport"+(mode==AnalysisMode.PERIOD_BASELINE?", baselineMetrics{peakTps,cpuPct,memPct,dbActiveSessions,poolUsedPct,avgRtMs}":"")+"。";
 }; }
 private String defaultTemplate(AnalysisMode m){return "你是{{role}}，请分析系统 {{system_name}}。";}
 private String nvl(String s,String d){return s==null||s.isBlank()?d:s;}
}
