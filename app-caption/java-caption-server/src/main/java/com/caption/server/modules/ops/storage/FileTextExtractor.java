package com.caption.server.modules.ops.storage;

import com.caption.server.config.CaptionFileProperties;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import org.apache.tika.Tika;
import org.springframework.stereotype.Service;

/** 将后台落盘文件解析为可供智能体阅读的纯文本，不暴露宿主机路径。 */
@Service
public class FileTextExtractor {
    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "txt", "log", "md", "csv", "json", "xml", "yaml", "yml", "ini", "conf", "html");

    private final CaptionFileProperties props;

    public FileTextExtractor(CaptionFileProperties props) {
        this.props = props;
    }

    public String extract(Path path, String fileName) {
        String extension = extension(fileName);
        try {
            String text = TEXT_EXTENSIONS.contains(extension)
                    ? decodeText(Files.readAllBytes(path))
                    : new Tika().parseToString(path.toFile());
            int limit = Math.max(1, props.getMaxExtractedChars());
            return text.length() <= limit ? text : text.substring(0, limit);
        } catch (Exception ex) {
            throw new IllegalStateException("解析文件正文失败: " + fileName, ex);
        }
    }

    private String decodeText(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16LE);
        }
        if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
            return new String(bytes, 2, bytes.length - 2, StandardCharsets.UTF_16BE);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException ignored) {
            return new String(bytes, Charset.forName("GB18030"));
        }
    }

    private String extension(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
