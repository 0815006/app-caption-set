package com.caption.server.modules.analysis.client;
import com.fasterxml.jackson.databind.JsonNode;
public record AgentEvent(String eventType,JsonNode payload,long seqNo,String runId,String sessionId,long timestamp){}
