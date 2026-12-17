package com.caption.server.modules.dictionary.skill.dto;

/** Skill 回滚请求：以旧版本内容生成新版本。 */
public record RollbackSkillRequest(String version, String note) {
}
