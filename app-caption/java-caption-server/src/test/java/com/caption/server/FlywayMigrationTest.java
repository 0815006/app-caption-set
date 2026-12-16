package com.caption.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

/** V1 迁移脚本静态契约校验（真实 MySQL 迁移已在联调环境执行验证）。 */
class FlywayMigrationTest {

    private String loadScript() throws IOException {
        return new ClassPathResource("db/migration/mysql/V1__init_caption_db.sql")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void containsAllThreeTablesWithRequiredConventions() throws IOException {
        String sql = loadScript();
        assertThat(sql).contains("CREATE TABLE sys_user")
                .contains("CREATE TABLE caption_session_ref")
                .contains("CREATE TABLE caption_audit_log");
        // 时间全用 BIGINT、布尔 TINYINT(1)、utf8mb4、索引带表名前缀
        assertThat(sql).contains("create_time   BIGINT").contains("TINYINT(1)")
                .contains("utf8mb4").contains("idx_caption_session_ref_user_id")
                .contains("idx_caption_audit_log_user_id").contains("idx_sys_user_username");
        assertThat(sql).doesNotContain("DATETIME").doesNotContain("TIMESTAMP(");
        // 跨库红线：不得引用 agent_core_db 表
        assertThat(sql).doesNotContain("agent_session").doesNotContain("agent_run")
                .doesNotContain("agent_core_db");
    }
}
