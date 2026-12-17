package com.caption.server.modules.dictionary.skill.dto;

/** Skill 发布新版本请求。 */
public record PublishSkillRequest(String role, String template, String note) {
}
