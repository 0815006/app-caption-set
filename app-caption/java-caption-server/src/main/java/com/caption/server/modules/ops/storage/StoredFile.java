package com.caption.server.modules.ops.storage;
public record StoredFile(String relativePath,String safeName,long sizeBytes,String checksumSha256) {}
