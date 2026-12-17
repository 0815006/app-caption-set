package com.caption.server.modules.dictionary;

import static org.assertj.core.api.Assertions.assertThat;

import com.caption.server.modules.dictionary.skill.service.SkillTemplateRenderer;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SkillTemplateRendererTest {

    private final SkillTemplateRenderer renderer = new SkillTemplateRenderer();

    @Test
    void replacesKnownVariablesAndKeepsUnknown() {
        String result = renderer.render("系统={{system}}，指标={{ metric }}，未知={{unknown}}，再次={{system}}",
                Map.of("system", "订单", "metric", "CPU"));
        assertThat(result).isEqualTo("系统=订单，指标=CPU，未知={{unknown}}，再次=订单");
    }

    @Test
    void handlesNullAndEmptyTemplate() {
        assertThat(renderer.render(null, Map.of())).isEmpty();
        assertThat(renderer.render("", Map.of())).isEmpty();
    }
}
