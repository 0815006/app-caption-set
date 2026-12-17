package com.caption.server.modules.dictionary.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data @TableName("model_stage_binding")
public class ModelStageBinding {
    @TableId(type=IdType.AUTO) private Long id;
    private String tenantId;
    private String stage;
    private Long modelId;
    private Long fallbackModelId;
    private Integer retryCount;
    private Integer timeoutSec;
    @TableField(fill=FieldFill.INSERT) private Long createTime;
    @TableField(fill=FieldFill.INSERT_UPDATE) private Long updateTime;
}
