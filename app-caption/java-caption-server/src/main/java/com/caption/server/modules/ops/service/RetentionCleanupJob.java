package com.caption.server.modules.ops.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.ops.entity.OpsFile;
import com.caption.server.modules.ops.entity.OpsFileVersion;
import com.caption.server.modules.ops.mapper.OpsFileMapper;
import com.caption.server.modules.ops.mapper.OpsFileVersionMapper;
import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 数据保留策略清理任务：
 * 1) 清理超过 chunkRetentionHours 的 chunks/ 中间产物目录，先归档到 backups/chunks/ 再移除；
 * 2) 将超过 retentionDays 的原件与历史版本归档到 backups/retention/ 并标记 deleted=1，写审计。
 * 全程不直接永久删除数据。
 */
@Slf4j
@Service
public class RetentionCleanupJob {

    private static final long DAY_MILLIS = 86_400_000L;
    private static final long HOUR_MILLIS = 3_600_000L;

    private final CaptionFileProperties props;
    private final OpsFileMapper files;
    private final OpsFileVersionMapper versions;
    private final AuditService audit;

    public RetentionCleanupJob(CaptionFileProperties props, OpsFileMapper files,
            OpsFileVersionMapper versions, AuditService audit) {
        this.props = props;
        this.files = files;
        this.versions = versions;
        this.audit = audit;
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "Asia/Shanghai")
    public void run() {
        runAt(System.currentTimeMillis());
    }

    public CleanupSummary runAt(long now) {
        int chunkDirs = cleanupExpiredChunks(now);
        int archivedFiles = cleanupExpiredFiles(now);
        log.info("保留策略清理完成: chunks={} files={}", chunkDirs, archivedFiles);
        return new CleanupSummary(chunkDirs, archivedFiles);
    }

    private int cleanupExpiredChunks(long now) {
        Path root = props.getRoot().toAbsolutePath().normalize();
        Path chunks = root.resolve("chunks");
        if (!Files.isDirectory(chunks)) return 0;
        long threshold = now - Math.max(1, props.getChunkRetentionHours()) * HOUR_MILLIS;
        int cleaned = 0;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(chunks)) {
            for (Path dir : stream) {
                if (!Files.isDirectory(dir)) continue;
                long modified = lastModified(dir);
                if (modified > threshold) continue;
                Path target = root.resolve("backups").resolve("chunks")
                        .resolve(dir.getFileName() + "_" + now);
                try {
                    moveDirectory(dir, target);
                    cleaned++;
                } catch (IOException ex) {
                    log.warn("归档过期 chunks 目录失败 {}: {}", dir, ex.getMessage());
                }
            }
        } catch (IOException ex) {
            log.warn("扫描 chunks 目录失败: {}", ex.getMessage());
        }
        return cleaned;
    }

    private int cleanupExpiredFiles(long now) {
        long threshold = now - Math.max(1, props.getRetentionDays()) * DAY_MILLIS;
        List<OpsFile> expired = files.selectList(new LambdaQueryWrapper<OpsFile>()
                .eq(OpsFile::getDeleted, false)
                .gt(OpsFile::getUploadedAt, 0L)
                .lt(OpsFile::getUploadedAt, threshold));
        int archived = 0;
        for (OpsFile file : expired) {
            try {
                String backupRel = archiveFile(file, now);
                file.setDeleted(true);
                file.setUpdateTime(now);
                files.updateById(file);
                audit.record(file.getUploadedBy() == null ? 0L : file.getUploadedBy(),
                        "retention_cleanup", "file", String.valueOf(file.getId()),
                        "", "", "ok", "超过保留期，已归档至 " + backupRel);
                archived++;
            } catch (Exception ex) {
                log.warn("归档过期文件失败 fileId={}: {}", file.getId(), ex.getMessage());
            }
        }
        return archived;
    }

    private String archiveFile(OpsFile file, long now) throws IOException {
        Path root = props.getRoot().toAbsolutePath().normalize();
        String tenant = safeSegment(file.getTenantId());
        String name = safeSegment(file.getSafeName() == null || file.getSafeName().isBlank()
                ? file.getFileName() : file.getSafeName());
        String backupRel = "backups/retention/" + tenant + "/" + file.getId() + "_" + now + "_" + name;
        Path backup = root.resolve(backupRel).normalize();
        if (!backup.startsWith(root)) throw new IOException("归档路径越出文件根目录");
        Files.createDirectories(backup.getParent());

        Path current = safeResolve(root, file.getStoragePath());
        if (current != null && Files.isRegularFile(current)) {
            Files.copy(current, backup, StandardCopyOption.REPLACE_EXISTING);
            Files.delete(current);
        }
        List<OpsFileVersion> history = versions.selectList(new LambdaQueryWrapper<OpsFileVersion>()
                .eq(OpsFileVersion::getFileId, file.getId()));
        for (OpsFileVersion v : history) {
            Path old = safeResolve(root, v.getStoragePath());
            if (old != null && Files.isRegularFile(old)) {
                Path oldBackup = backup.resolveSibling(backup.getFileName() + "_v" + v.getVersion());
                Files.copy(old, oldBackup, StandardCopyOption.REPLACE_EXISTING);
                Files.delete(old);
            }
        }
        return backupRel;
    }

    private Path safeResolve(Path root, String relative) {
        if (relative == null || relative.isBlank() || relative.indexOf('\0') >= 0) return null;
        Path p = Path.of(relative);
        if (p.isAbsolute()) return null;
        Path resolved = root.resolve(p).normalize();
        return resolved.startsWith(root) ? resolved : null;
    }

    private long lastModified(Path dir) {
        try (var walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile)
                    .mapToLong(p -> {
                        try { return Files.getLastModifiedTime(p).toMillis(); }
                        catch (IOException ex) { return 0L; }
                    })
                    .max().orElseGet(() -> {
                        try { return Files.getLastModifiedTime(dir).toMillis(); }
                        catch (IOException ex) { return 0L; }
                    });
        } catch (IOException ex) {
            return 0L;
        }
    }

    private void moveDirectory(Path source, Path target) throws IOException {
        Path unique = target;
        if (Files.exists(unique)) unique = target.resolveSibling(target.getFileName() + "_" + UUID.randomUUID());
        Files.createDirectories(unique.getParent());
        try (var walk = Files.walk(source)) {
            for (Path p : walk.sorted(Comparator.naturalOrder()).toList()) {
                Path dest = unique.resolve(source.relativize(p));
                if (Files.isDirectory(p)) Files.createDirectories(dest);
                else Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        try (var walk = Files.walk(source)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.delete(p); } catch (IOException ex) { throw new IllegalStateException(ex); }
            });
        }
    }

    private String safeSegment(String value) {
        if (value == null || value.isBlank()) return "unknown";
        return value.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    public record CleanupSummary(int chunkDirs, int archivedFiles) {}
}
