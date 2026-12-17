package com.caption.server.modules.ops.entity;
import com.baomidou.mybatisplus.annotation.*;import lombok.Data;
@Data @TableName("ops_batch") public class OpsBatch{
 @TableId(type=IdType.AUTO) private Long id;private String tenantId;private Long systemId;private String title;private Long periodId;
 private String captureWindow;private String operatorName;private String remark;private Long createdBy;
 @TableField(fill=FieldFill.INSERT)private Long createTime;@TableField(fill=FieldFill.INSERT_UPDATE)private Long updateTime;}
