package com.caption.server.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data @Component @ConfigurationProperties(prefix="caption.file")
public class CaptionFileProperties {
    private Path root;
    private long maxSizeBytes=52_428_800L;
    private List<String> allowedExtensions=new ArrayList<>(List.of("txt","log","md","csv","json","xml","yaml","yml","ini","conf","html","pdf","docx","xlsx"));
    private int retentionDays=365;
    /** chunks 中间产物保留小时数，超期由 RetentionCleanupJob 归档清理。 */
    private int chunkRetentionHours=24;
    /** 单次解析允许保留的最大正文字符数，避免异常文档耗尽内存。 */
    private int maxExtractedChars=5_000_000;
    /** 智能体未指定 limit 时默认返回的字符数。 */
    private int agentReadDefaultChars=20_000;
    /** 智能体单次读取允许的最大字符数。 */
    private int agentReadMaxChars=100_000;
}
