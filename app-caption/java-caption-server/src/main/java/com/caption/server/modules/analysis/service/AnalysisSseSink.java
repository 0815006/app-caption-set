package com.caption.server.modules.analysis.service;
import com.caption.server.modules.analysis.client.AgentEvent;
@FunctionalInterface public interface AnalysisSseSink { void onEvent(AgentEvent event); }
