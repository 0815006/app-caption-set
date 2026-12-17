package com.caption.server.modules.forecast.alert.dto;import java.math.BigDecimal;public record CountdownRequest(Long systemId,String eventName,Long targetDate,BigDecimal targetMultiplier){}
