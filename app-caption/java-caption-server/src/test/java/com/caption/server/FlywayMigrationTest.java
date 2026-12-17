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

    private String loadV2Script() throws IOException {
        return new ClassPathResource("db/migration/mysql/V2__init_config_and_system.sql")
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

    @Test
    void v2MigrationContainsConfigTablesAndSeeds() throws IOException {
        String sql = loadV2Script();
        assertThat(sql).contains("ALTER TABLE sys_user ADD COLUMN role")
                .contains("CREATE TABLE metric_definition")
                .contains("CREATE TABLE business_period")
                .contains("CREATE TABLE file_category")
                .contains("CREATE TABLE skill_definition")
                .contains("CREATE TABLE skill_revision")
                .contains("CREATE TABLE model_routing")
                .contains("CREATE TABLE model_stage_binding")
                .contains("CREATE TABLE caption_setting")
                .contains("CREATE TABLE managed_system")
                .contains("CREATE TABLE system_metric_binding");
        // 23 项指标 code 全部有种子
        String[] codes = {
            "OS_CPU_PEAK", "OS_LOAD_RATIO", "OS_MEM_USED", "OS_SWAP_USED", "IO_DISK_USED",
            "IO_DISK_IOPS", "IO_DISK_AWAIT", "NET_NIC_UTIL", "NET_TCP_TIMEWAIT",
            "BIZ_TPS_PEAK", "BIZ_RT_AVG", "BIZ_SUCC_RATE", "DB_ACTIVE_SESSIONS",
            "DB_LOCK_WAITS", "DB_REDO_SYNC_MS", "DB_POOL_ACTIVE", "GW_CONCURRENT_CONN",
            "NGX_ACCEPT_QUEUE", "REDIS_HIT_RATE", "JVM_STW_MAX", "JVM_OLD_GEN_PCT",
            "INS_BATCH_DURATION", "MQ_CONSUMER_LAG"
        };
        for (String code : codes) {
            assertThat(sql).contains("'" + code + "'");
        }
        // 6 时期 / 5 Skill / 4 默认设置
        assertThat(sql).contains("DAILY_BASE", "MONTH_END", "YEAR_END", "SPRING_FEST",
                "PROMO_1111", "POST_RELEASE");
        assertThat(sql).contains("SKILL_SINGLE_FILE_ANALYSIS", "SKILL_PERIOD_BASELINE_BUILD",
                "SKILL_MULTI_PERIOD_COMPARE", "SKILL_CAPACITY_FORECAST", "SKILL_EMERGENCY_PLAN");
        assertThat(sql).contains("forecast.scenario_float_pct", "forecast.baseline_stale_days",
                "model.single_run_token_budget", "model.monthly_budget_tokens");
        assertThat(sql).doesNotContain("DATETIME").doesNotContain("agent_core_db");
    }
}
