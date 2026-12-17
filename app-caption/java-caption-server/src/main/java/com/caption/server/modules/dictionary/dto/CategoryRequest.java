package com.caption.server.modules.dictionary.dto;

/** 文件类目新建/更新请求。 */
public record CategoryRequest(
        String code,
        String name,
        Long boundSkillId,
        String description,
        Integer sortOrder,
        Boolean enabled) {
}
