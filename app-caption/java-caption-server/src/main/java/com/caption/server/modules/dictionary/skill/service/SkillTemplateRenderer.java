package com.caption.server.modules.dictionary.skill.service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Skill 模板变量渲染：{{key}} 精确替换，未知变量保留原样。 */
@Slf4j
@Component
public class SkillTemplateRenderer {

    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*\\}\\}");

    public String render(String template, Map<String, String> vars) {
        if (template == null) {
            return "";
        }
        Matcher matcher = VAR_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = vars == null ? null : vars.get(key);
            if (value == null) {
                log.warn("Skill 模板存在未知变量: {}", key);
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
