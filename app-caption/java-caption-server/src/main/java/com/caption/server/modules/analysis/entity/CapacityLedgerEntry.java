package com.caption.server.modules.analysis.entity;
import com.baomidou.mybatisplus.annotation.*;import java.math.BigDecimal;import lombok.Data;
@Data @TableName("capacity_ledger_entry") public class CapacityLedgerEntry{
 @TableId(type=IdType.AUTO)private Long id;private String tenantId;private Long systemId;private Long periodId;private String metricCode;private String metricName;private String unit;
 private BigDecimal numericValue;private String rawValue;private BigDecimal saturationPct;private String status;private Long reportId;private Long fileId;private Long batchId;private String evidenceNote;private Long recordedAt;
 @TableField(fill=FieldFill.INSERT)private Long createTime;}
