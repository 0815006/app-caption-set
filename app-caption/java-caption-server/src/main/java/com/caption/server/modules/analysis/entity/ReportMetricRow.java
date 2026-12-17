package com.caption.server.modules.analysis.entity;
import com.baomidou.mybatisplus.annotation.*;import java.math.BigDecimal;import lombok.Data;
@Data @TableName("report_metric_row") public class ReportMetricRow{
 @TableId(type=IdType.AUTO)private Long id;private Long reportId;private String code;private String name;private String unit;private String extractedValue;private String thresholdRule;
 private BigDecimal saturationPct;private String status;private String evidenceNote;private Integer sortOrder;
 @TableField(fill=FieldFill.INSERT)private Long createTime;@TableField(fill=FieldFill.INSERT_UPDATE)private Long updateTime;}
