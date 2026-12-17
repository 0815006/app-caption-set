package com.caption.server.modules.dictionary.dto;

/** 指标新建/更新请求。 */
public record MetricRequest(
        String code,
        String name,
        String dimension,
        String unit,
        String warnThreshold,
        String critThreshold,
        Integer weight,
        Boolean isMandatory,
        String promptHint,
        Integer sortOrder,
        Boolean enabled) {
}
