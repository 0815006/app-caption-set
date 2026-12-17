package com.caption.server.modules.analysis.controller;

import com.caption.server.common.api.Result;
import com.caption.server.common.security.*;
import com.caption.server.modules.analysis.client.AgentEvent;
import com.caption.server.modules.analysis.service.AnalysisOrchestrator;
import com.caption.server.modules.auth.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController @RequestMapping("/api/analysis")
public class AnalysisController {
    private final AnalysisOrchestrator orchestrator;
    private final ObjectMapper json;
    public AnalysisController(AnalysisOrchestrator o,ObjectMapper j){orchestrator=o;json=j;}

    @PostMapping(value="/files/{fileId}/run",produces={MediaType.TEXT_EVENT_STREAM_VALUE,MediaType.APPLICATION_JSON_VALUE})
    @RequireRole({Role.OPS_ENGINEER,Role.ADMIN})
    public ResponseEntity<StreamingResponseBody> run(@PathVariable long fileId) {
        UserContext.CurrentUser user=UserContext.require();
        var claim=orchestrator.claim(fileId,user);
        StreamingResponseBody body=out->orchestrator.execute(claim,e->{
            try{
                ObjectNode envelope=json.createObjectNode();
                envelope.put("session_id",e.sessionId());envelope.put("run_id",e.runId());envelope.put("seq_no",e.seqNo());envelope.put("timestamp",e.timestamp());envelope.set("payload",e.payload()==null?json.createObjectNode():e.payload());
                out.write(("event: "+e.eventType()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.write(("data: "+json.writeValueAsString(envelope)+"\n\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));out.flush();
            }catch(Exception ex){throw new RuntimeException("SSE 写出失败",ex);}
        });
        return ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).header("Cache-Control","no-cache").header("X-Accel-Buffering","no").body(body);
    }

    @PostMapping("/runs/{runId}/cancel")
    public Result<Void> cancel(@PathVariable String runId){
        orchestrator.cancel(UserContext.require(),runId);return Result.ok(null);
    }

    @GetMapping("/files/{fileId}/status")
    public Result<Map<String,Object>> status(@PathVariable long fileId){return Result.ok(orchestrator.status(UserContext.require(),fileId));}
}
