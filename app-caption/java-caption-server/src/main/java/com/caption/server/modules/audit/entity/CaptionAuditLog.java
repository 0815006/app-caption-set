package com.caption.server.modules.audit.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 审计日志：只记动作与关联 ID 摘要，不记高频流式明细。 */
@Data
@TableName("caption_audit_log")
public class CaptionAuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String action;

    private String targetType;

    private String targetId;

    private String sessionId;

    private String runId;

    private String resultStatus;

    private String detailSummary;

    @TableField(fill = FieldFill.INSERT)
    private Long createTime;
}
