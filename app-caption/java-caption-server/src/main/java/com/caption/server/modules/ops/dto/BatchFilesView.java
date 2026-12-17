package com.caption.server.modules.ops.dto; import java.util.List; public record BatchFilesView(List<OpsFileView> files,long archivedCount,long totalCount){}
