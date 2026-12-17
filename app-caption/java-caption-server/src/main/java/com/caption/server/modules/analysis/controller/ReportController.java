package com.caption.server.modules.analysis.controller;
import com.caption.server.common.api.Result;import com.caption.server.modules.analysis.entity.*;import com.caption.server.modules.analysis.service.ReportQueryService;import com.caption.server.modules.auth.UserContext;import java.util.*;import org.springframework.http.*;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/analysis") public class ReportController{
 private final ReportQueryService q;public ReportController(ReportQueryService q){this.q=q;}
 @GetMapping("/reports") public Result<List<AnalysisReport>> list(@RequestParam(required=false)Long systemId,@RequestParam(required=false)Long periodId,@RequestParam(required=false)String categoryId,@RequestParam(required=false)String mode){return Result.ok(q.list(UserContext.require(),systemId,periodId,categoryId,mode));}
 @GetMapping("/reports/{id}") public Result<Map<String,Object>> detail(@PathVariable Long id){return Result.ok(q.detail(UserContext.require(),id));}
 @GetMapping(value="/reports/{id}/export",produces=MediaType.TEXT_MARKDOWN_VALUE) public ResponseEntity<String> export(@PathVariable Long id){return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/markdown;charset=UTF-8")).body(q.export(UserContext.require(),id));}
 @GetMapping("/reports/{id}/diff/{otherId}") public Result<Map<String,Object>> diff(@PathVariable Long id,@PathVariable Long otherId){return Result.ok(q.diff(UserContext.require(),id,otherId));}
 @GetMapping("/ledger/trend") public Result<List<CapacityLedgerEntry>> trend(@RequestParam(required=false)Long systemId,@RequestParam(required=false)String metricCode,@RequestParam(required=false)Long from,@RequestParam(required=false)Long to){return Result.ok(q.trend(UserContext.require(),systemId,metricCode,from,to));}
}
