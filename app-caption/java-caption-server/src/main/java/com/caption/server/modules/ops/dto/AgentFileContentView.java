package com.caption.server.modules.ops.dto;

/** 智能体分段读取后台文件时返回的正文与游标。 */
public record AgentFileContentView(
        long fileId,
        String fileName,
        String contentType,
        int version,
        String text,
        int offset,
        int limit,
        int totalChars,
        boolean truncated,
        Integer nextOffset,
        String checksumSha256) {
}
