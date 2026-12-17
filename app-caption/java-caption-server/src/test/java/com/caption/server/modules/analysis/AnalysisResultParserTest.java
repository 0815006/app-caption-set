package com.caption.server.modules.analysis;
import static org.assertj.core.api.Assertions.*;
import com.caption.server.modules.analysis.parse.*;import com.caption.server.modules.analysis.prompt.AnalysisMode;import org.junit.jupiter.api.Test;
class AnalysisResultParserTest{
 private final AnalysisResultParser p=new AnalysisResultParser();
 private String ok(String metrics){return "{\"healthScore\":88,\"status\":\"warning\",\"headlineSummary\":\"摘要\",\"topBottlenecks\":[],\"extractedMetrics\":"+metrics+",\"markdownReport\":\"# 报告\"}";}
 @Test void parsesFencedJson(){var n=p.parse(AnalysisMode.SINGLE_FILE,"```json\n"+ok("[]")+"\n```");assertThat(n.path("healthScore").asInt()).isEqualTo(88);}
 @Test void validatesMissingRuleAndBottleneckLimit(){
  assertThatThrownBy(()->p.parse(AnalysisMode.SINGLE_FILE,"{\"status\":\"healthy\"}")).isInstanceOf(AnalysisResultInvalidException.class).hasMessageContaining("healthScore");
  assertThatThrownBy(()->p.parse(AnalysisMode.SINGLE_FILE,ok("[{\"code\":\"X\",\"status\":\"missing\",\"extractedValue\":\"未在文本中检出\",\"saturationPct\":50}]"))).isInstanceOf(AnalysisResultInvalidException.class);
  assertThat(p.parse(AnalysisMode.SINGLE_FILE,ok("[{\"code\":\"X\",\"status\":\"missing\",\"extractedValue\":\"未在文本中检出\",\"saturationPct\":-1}]"))).isNotNull();
  assertThatThrownBy(()->p.parse(AnalysisMode.SINGLE_FILE,"{\"healthScore\":80,\"status\":\"healthy\",\"headlineSummary\":\"s\",\"topBottlenecks\":[1,2,3,4],\"extractedMetrics\":[],\"markdownReport\":\"m\"}")).hasMessageContaining("topBottlenecks");
 }
}
