package com.caption.server.modules.dictionary.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** Skill 版本快照（不可篡改）。 */
@Data
@TableName("skill_revision")
public class SkillRevision {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long skillId;
    private String version;
    private String role;
    private String template;
    private String note;
    private Long createdBy;
    @TableField(fill = FieldFill.INSERT)
    private Long createTime;
}
