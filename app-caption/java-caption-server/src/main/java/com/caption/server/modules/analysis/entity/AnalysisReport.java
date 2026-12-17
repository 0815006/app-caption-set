package com.caption.server.modules.analysis.entity;
import com.baomidou.mybatisplus.annotation.*;import lombok.Data;
@Data @TableName("analysis_report") public class AnalysisReport{
 @TableId(type=IdType.AUTO)private Long id;private String tenantId;private Long systemId;private Long batchId;private Long fileId;private Long periodId;private String categoryId;private String analysisMode;
 private String title;private Boolean isBaseline;private Integer healthScore;private String status;private String headlineSummary;private String topBottlenecks;private String markdownReport;private String chunkMeta;private String resultJson;
 private String confidence;private String assumptions;private Integer fileVersion;private String sessionId;private String runId;private Long createdBy;
 @TableField(fill=FieldFill.INSERT)private Long createTime;@TableField(fill=FieldFill.INSERT_UPDATE)private Long updateTime;}
