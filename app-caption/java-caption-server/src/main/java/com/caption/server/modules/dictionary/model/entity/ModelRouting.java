package com.caption.server.modules.dictionary.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import lombok.Data;

@Data @TableName("model_routing")
public class ModelRouting {
    @TableId(type=IdType.AUTO) private Long id;
    private String tenantId;
    private String name;
    private String providerLabel;
    private String modelName;
    private String baseUrl;
    private String apiKeyCipher;
    private Integer tokenLimit;
    private String chunkStrategy;
    private Boolean isPrimary;
    private Boolean enabled;
    private String description;
    @TableField("price_input_per_1k") private BigDecimal priceInputPer1k;
    @TableField("price_output_per_1k") private BigDecimal priceOutputPer1k;
    private Integer sortOrder;
    @TableField(fill=FieldFill.INSERT) private Long createTime;
    @TableField(fill=FieldFill.INSERT_UPDATE) private Long updateTime;
}
