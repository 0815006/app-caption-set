package com.caption.server.modules.dictionary.model.dto;
import java.math.BigDecimal;
import java.util.List;
public record TokenUsageView(long totalPromptTokens,long totalCompletionTokens,BigDecimal totalCost,
 boolean usageAvailable,List<Item> items) {
  public record Item(Long systemId,String modelName,long totalTokens,BigDecimal cost) {}
}
