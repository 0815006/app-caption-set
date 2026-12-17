package com.caption.server.modules.ops.entity;
import com.baomidou.mybatisplus.annotation.*;import lombok.Data;
@Data @TableName("ops_file_version") public class OpsFileVersion{
 @TableId(type=IdType.AUTO)private Long id;private Long fileId;private Integer version;private String storagePath;private Long sizeBytes;private String checksumSha256;
 private String note;private Long createdBy;@TableField(fill=FieldFill.INSERT)private Long createTime;}
