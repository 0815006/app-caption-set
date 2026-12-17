package com.caption.server.modules.ops.entity;
import com.baomidou.mybatisplus.annotation.*;import lombok.Data;
@Data @TableName("ops_file") public class OpsFile{
 @TableId(type=IdType.AUTO) private Long id;private String tenantId;private Long systemId;private Long batchId;private String fileName;private String safeName;
 private Long categoryId;private Long periodId;private String captureWindow;private String remark;private String storagePath;private Long sizeBytes;private String checksumSha256;
 private String contentType;private Integer version;private String status;private String errorMsg;private Long analysisId;private String currentRunId;private String currentSessionId;
 private String sourceType;private Long sourceFileId;private Boolean deleted;private Long uploadedBy;private Long uploadedAt;
 @TableField(fill=FieldFill.INSERT)private Long createTime;@TableField(fill=FieldFill.INSERT_UPDATE)private Long updateTime;}
