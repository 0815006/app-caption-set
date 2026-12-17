package com.caption.server.modules.dictionary.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data @TableName("caption_setting")
public class CaptionSetting {
    @TableId(type=IdType.AUTO) private Long id;
    private String tenantId;
    private String settingKey;
    private String settingValue;
    @TableField(fill=FieldFill.INSERT) private Long createTime;
    @TableField(fill=FieldFill.INSERT_UPDATE) private Long updateTime;
}
