package com.caption.server.modules.dictionary.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import lombok.Data;

@Data @TableName("token_usage_record")
public class TokenUsageRecord {
    @TableId(type=IdType.AUTO) private Long id;
    private String tenantId;
    private Long systemId;
    private Long reportId;
    private String sessionId;
    private String runId;
    private String stage;
    private String modelName;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
    private BigDecimal costAmount;
    private Long recordedAt;
    private Boolean usageAvailable;
    @TableField(fill=FieldFill.INSERT) private Long createTime;
}
