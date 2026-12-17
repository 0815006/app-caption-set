package com.caption.server.modules.system.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
@Data @TableName("managed_system") public class ManagedSystem {
 @TableId(type=IdType.AUTO) private Long id; private String tenantId; private String name; private String code;
 private String businessLine; private String tier; private String owner; private String architecture;
 private Integer healthScore; private String status; private String bottleneckSummary; private Long lastAnalyzedAt;
 private Long createdBy; @TableField(fill=FieldFill.INSERT) private Long createTime; @TableField(fill=FieldFill.INSERT_UPDATE) private Long updateTime;
}
