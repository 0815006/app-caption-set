package com.caption.server.modules.system.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data @TableName("system_metric_binding") public class SystemMetricBinding {
 @TableId(type=IdType.AUTO) private Long id; private Long systemId; private Long metricId; private String tenantId;
 @TableField(fill=FieldFill.INSERT) private Long createTime; @TableField(fill=FieldFill.INSERT_UPDATE) private Long updateTime;
}
