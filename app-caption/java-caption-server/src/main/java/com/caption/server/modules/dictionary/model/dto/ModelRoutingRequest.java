package com.caption.server.modules.dictionary.model.dto;
import java.math.BigDecimal;
public record ModelRoutingRequest(String name,String providerLabel,String modelName,String baseUrl,String apiKey,
 Boolean clearApiKey,Integer tokenLimit,String chunkStrategy,Boolean isPrimary,Boolean enabled,String description,
 BigDecimal priceInputPer1k,BigDecimal priceOutputPer1k,Integer sortOrder) {}
