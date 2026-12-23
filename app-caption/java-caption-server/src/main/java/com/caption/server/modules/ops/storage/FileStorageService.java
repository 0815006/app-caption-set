package com.caption.server.modules.ops.storage;

import com.caption.server.config.CaptionFileProperties;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class FileStorageService {
    private final CaptionFileProperties props;
    public FileStorageService(CaptionFileProperties props){this.props=props;}

    @PostConstruct
    public void initialize() {
        if (props.getRoot() == null) {
            throw new IllegalStateException("caption.file.root 未配置");
        }
        try {
            Files.createDirectories(props.getRoot());
            for(String d:new String[]{"uploads","reports","chunks","backups"}) Files.createDirectories(props.getRoot().resolve(d));
            if(!Files.isWritable(props.getRoot())) throw new IllegalStateException("文件根目录不可写: "+props.getRoot());
        } catch(IOException ex){throw new IllegalStateException("初始化文件根目录失败: "+props.getRoot(),ex);}
    }

    public StoredFile store(long tenantId,String systemCode,long batchId,long fileId,int version,
            String originalName,byte[] content,String sourceType) {
        return store(String.valueOf(tenantId),systemCode,batchId,fileId,version,originalName,content,sourceType);
    }

    public StoredFile store(String tenantId,String systemCode,long batchId,long fileId,int version,
            String originalName,byte[] content,String sourceType) {
        if(content==null) throw new FileValidationException("文件内容为空");
        if(content.length>props.getMaxSizeBytes()) throw new FileValidationException("文件超过大小上限");
        String safe=safeName(originalName);
        validateExtension(safe);
        String rel="uploads/"+safeSegment(tenantId)+"/"+safeSegment(systemCode)+"/"+batchId
                +(("DERIVED".equalsIgnoreCase(sourceType))?"/derived/":"/")+fileId+"_v"+version+"_"+safe;
        Path target=resolveSafe(rel);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target,content,StandardOpenOption.CREATE_NEW);
            return new StoredFile(rel.replace('\\','/'),safe,content.length,sha256(content));
        } catch(IOException ex){throw new IllegalStateException("文件落盘失败",ex);}
    }

    public Path resolveSafe(String relativePath) {
        if(relativePath==null||relativePath.isBlank()||relativePath.indexOf('\0')>=0) throw new FileValidationException("文件路径非法");
        Path p=Path.of(relativePath);
        if(p.isAbsolute()) throw new FileValidationException("禁止绝对路径");
        for(Path part:p) if("..".equals(part.toString())) throw new FileValidationException("禁止路径穿越");
        Path root=props.getRoot().toAbsolutePath().normalize();
        Path resolved=root.resolve(p).normalize();
        if(!resolved.startsWith(root)) throw new FileValidationException("路径越出文件根目录");
        return resolved;
    }

    public String readText(String relativePath,int maxChars) {
        try {
            String text=Files.readString(resolveSafe(relativePath),StandardCharsets.UTF_8);
            return maxChars>0&&text.length()>maxChars?text.substring(0,maxChars):text;
        } catch(IOException ex){throw new IllegalStateException("读取文件失败",ex);}
    }

    public void archiveAndRemove(String relativePath) {
        Path source=resolveSafe(relativePath);
        if(!Files.exists(source)) return;
        try {
            Path backup=props.getRoot().resolve("backups").resolve(UUID.randomUUID()+"_"+source.getFileName()).normalize();
            Files.createDirectories(backup.getParent());
            Files.copy(source,backup,StandardCopyOption.REPLACE_EXISTING);
            Files.delete(source);
        } catch(IOException ex){throw new IllegalStateException("归档文件失败",ex);}
    }

    public String safeName(String original) {
        String raw=original==null?"":original;
        raw=raw.replaceAll("[\\\\/]","_").replaceAll("[\\p{Cntrl}]","_").replaceAll("[^\\p{IsHan}A-Za-z0-9._-]","_");
        while(raw.startsWith(".")) raw=raw.substring(1);
        if(raw.isBlank()) raw="file.txt";
        return raw.length()>120?raw.substring(raw.length()-120):raw;
    }

    public String checksum(byte[] content){return sha256(content);}
    private void validateExtension(String name){
        int i=name.lastIndexOf('.'); String ext=i<0?"":name.substring(i+1).toLowerCase(Locale.ROOT);
        boolean ok=props.getAllowedExtensions().stream().anyMatch(e->e.equalsIgnoreCase(ext));
        if(!ok) throw new FileValidationException("不支持的文件类型: "+ext);
    }
    private String safeSegment(String value){return value==null?"unknown":value.replaceAll("[^A-Za-z0-9._-]","_");}
    private String sha256(byte[] content){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));}catch(Exception e){throw new IllegalStateException(e);}}
}
