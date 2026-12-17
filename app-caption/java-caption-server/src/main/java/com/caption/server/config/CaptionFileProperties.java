package com.caption.server.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data @Component @ConfigurationProperties(prefix="caption.file")
public class CaptionFileProperties {
    private Path root=Path.of("D:\\data\\caption");
    private long maxSizeBytes=52_428_800L;
    private List<String> allowedExtensions=new ArrayList<>(List.of("txt","log","md","csv","json","xml","yaml","yml","ini","conf","html","pdf","docx","xlsx"));
    private int retentionDays=365;
    /** chunks 中间产物保留小时数，超期由 RetentionCleanupJob 归档清理。 */
    private int chunkRetentionHours=24;
}
