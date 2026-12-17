package com.caption.server.modules.analysis.client;
public record RunOutcome(boolean success,String resultJson,String sessionId,String runId,String errorCode,String errorMessage,boolean usageAvailable,int promptTokens,int completionTokens,String modelName){}
