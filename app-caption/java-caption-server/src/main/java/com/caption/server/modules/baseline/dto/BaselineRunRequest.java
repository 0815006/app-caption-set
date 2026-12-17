package com.caption.server.modules.baseline.dto; import java.util.List; public record BaselineRunRequest(Long systemId,Long periodId,List<Long> reportIds){}
