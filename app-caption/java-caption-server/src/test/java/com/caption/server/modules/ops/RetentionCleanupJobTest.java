package com.caption.server.modules.ops;

import static org.assertj.core.api.Assertions.assertThat;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.audit.entity.CaptionAuditLog;
import com.caption.server.modules.audit.mapper.CaptionAuditLogMapper;
import com.caption.server.modules.ops.entity.OpsFile;
import com.caption.server.modules.ops.mapper.OpsFileMapper;
import com.caption.server.modules.ops.service.RetentionCleanupJob;
import com.caption.server.modules.ops.storage.FileStorageService;
import com.caption.server.modules.ops.storage.StoredFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class RetentionCleanupJobTest {

    @Autowired RetentionCleanupJob job;
    @Autowired OpsFileMapper files;
    @Autowired CaptionAuditLogMapper audit;
    @Autowired CaptionFileProperties props;
    @Autowired FileStorageService storage;

    private final long now = System.currentTimeMillis();

    @BeforeEach
    void setUp() {
        files.delete(null);
        props.setRetentionDays(30);
        props.setChunkRetentionHours(24);
    }

    @AfterEach
    void restore() {
        props.setRetentionDays(365);
        props.setChunkRetentionHours(24);
    }

    @Test
    void cleansExpiredChunksButKeepsFreshOnes() throws IOException {
        Path chunks = props.getRoot().resolve("chunks");
        Path oldDir = chunks.resolve("run-old-" + now);
        Path freshDir = chunks.resolve("run-fresh-" + now);
        Files.createDirectories(oldDir);
        Files.createDirectories(freshDir);
        Path oldFile = Files.writeString(oldDir.resolve("chunk.txt"), "old");
        Files.writeString(freshDir.resolve("chunk.txt"), "fresh");
        Files.setLastModifiedTime(oldFile, FileTime.fromMillis(now - 48L * 3_600_000L));

        var summary = job.runAt(now);

        assertThat(summary.chunkDirs()).isGreaterThanOrEqualTo(1);
        assertThat(oldDir).doesNotExist();
        assertThat(freshDir).exists();
        Path backup = props.getRoot().resolve("backups/chunks")
                .resolve(oldDir.getFileName() + "_" + now).resolve("chunk.txt");
        assertThat(backup).exists();
    }

    @Test
    void archivesExpiredFilesMarksDeletedAndWritesAudit() throws IOException {
        OpsFile expired = insertFile("expired-" + System.nanoTime() + ".log", now - 40L * 86_400_000L);
        OpsFile fresh = insertFile("fresh-" + System.nanoTime() + ".log", now - 1L * 86_400_000L);
        Path expiredPath = storage.resolveSafe(expired.getStoragePath());
        Path freshPath = storage.resolveSafe(fresh.getStoragePath());

        var summary = job.runAt(now);

        assertThat(summary.archivedFiles()).isEqualTo(1);
        assertThat(files.selectById(expired.getId()).getDeleted()).isTrue();
        assertThat(expiredPath).doesNotExist();
        assertThat(props.getRoot().resolve("backups/retention/t-ret/" + expired.getId() + "_" + now + "_" + expired.getSafeName()))
                .exists();
        assertThat(files.selectById(fresh.getId()).getDeleted()).isFalse();
        assertThat(freshPath).exists();
        List<CaptionAuditLog> logs = audit.selectList(new LambdaQueryWrapper<CaptionAuditLog>()
                .eq(CaptionAuditLog::getAction, "retention_cleanup")
                .eq(CaptionAuditLog::getTargetId, String.valueOf(expired.getId())));
        assertThat(logs).isNotEmpty();
        assertThat(logs.get(0).getResultStatus()).isEqualTo("ok");
    }

    private OpsFile insertFile(String name, long uploadedAt) {
        OpsFile f = new OpsFile();
        f.setTenantId("t-ret");
        f.setSystemId(1L);
        f.setBatchId(1L);
        f.setFileName(name);
        f.setSafeName(name);
        f.setCategoryId(1L);
        f.setPeriodId(1L);
        f.setCaptureWindow("");
        f.setRemark("");
        f.setStoragePath("");
        f.setSizeBytes(0L);
        f.setChecksumSha256("");
        f.setContentType("text/plain");
        f.setVersion(1);
        f.setStatus("archived");
        f.setErrorMsg("");
        f.setSourceType("UPLOAD");
        f.setDeleted(false);
        f.setUploadedBy(1L);
        f.setUploadedAt(uploadedAt);
        files.insert(f);
        StoredFile stored = storage.store("t-ret", "SYS", 1L, f.getId(), 1, name,
                name.getBytes(StandardCharsets.UTF_8), "UPLOAD");
        f.setStoragePath(stored.relativePath());
        f.setSizeBytes(stored.sizeBytes());
        f.setChecksumSha256(stored.checksumSha256());
        files.updateById(f);
        return f;
    }
}
