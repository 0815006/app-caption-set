package com.caption.server.modules.system.dto;
import com.caption.server.modules.dictionary.entity.MetricDefinition;
import com.caption.server.modules.system.entity.ManagedSystem;
import java.util.List;
public record SystemView(ManagedSystem system,List<MetricDefinition> metrics) {}
