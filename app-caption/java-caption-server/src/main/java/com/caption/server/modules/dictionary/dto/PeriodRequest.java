package com.caption.server.modules.dictionary.dto;

import java.math.BigDecimal;

/** 业务时期新建/更新请求。 */
public record PeriodRequest(
        String code,
        String name,
        String importance,
        BigDecimal defaultMultiplier,
        Integer sortOrder,
        Boolean enabled) {
}
