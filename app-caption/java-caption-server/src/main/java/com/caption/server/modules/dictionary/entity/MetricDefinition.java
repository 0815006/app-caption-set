package com.caption.server.modules.dictionary.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 指标定义（caption_db.metric_definition）。 */
@Data
@TableName("metric_definition")
public class MetricDefinition {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String code;
    private String name;
    private String dimension;
    private String unit;
    private String warnThreshold;
    private String critThreshold;
    private Integer weight;
    private Boolean isMandatory;
    private String promptHint;
    private Integer sortOrder;
    private Boolean enabled;
    @TableField(fill = FieldFill.INSERT)
    private Long createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateTime;
}
