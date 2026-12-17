package com.caption.server.modules.dictionary.model.dto;
public record PingResult(boolean ok,long latencyMs,String modelName,String message) {}
