package com.caption.server.modules.ops.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.caption.server.common.exception.BizException;
import com.caption.server.config.CaptionFileProperties;
import com.caption.server.modules.audit.service.AuditService;
import com.caption.server.modules.dictionary.mapper.BusinessPeriodMapper;
import com.caption.server.modules.dictionary.mapper.FileCategoryMapper;
import com.caption.server.modules.ops.entity.OpsFile;
import com.caption.server.modules.ops.mapper.OpsFileMapper;
import com.caption.server.modules.ops.mapper.OpsFileVersionMapper;
import com.caption.server.modules.ops.storage.FileStorageService;
import com.caption.server.modules.ops.storage.FileTextExtractor;
import com.caption.server.modules.system.service.SystemService;
import org.junit.jupiter.api.Test;

class OpsFileServiceAgentContentTest {
    @Test
    void rejectsFileOwnedByAnotherUserInSameTenant() {
        OpsFileMapper files = mock(OpsFileMapper.class);
        OpsFile file = new OpsFile();
        file.setId(9L);
        file.setTenantId("default");
        file.setUploadedBy(7L);
        file.setDeleted(false);
        when(files.selectById(9L)).thenReturn(file);
        OpsFileService service = new OpsFileService(
                files,
                mock(OpsFileVersionMapper.class),
                mock(OpsBatchService.class),
                mock(SystemService.class),
                mock(FileStorageService.class),
                mock(FileTextExtractor.class),
                new CaptionFileProperties(),
                mock(AuditService.class),
                mock(FileCategoryMapper.class),
                mock(BusinessPeriodMapper.class));

        assertThatThrownBy(() -> service.agentContent(8L, "default", 9L, 0, null))
                .isInstanceOf(BizException.class)
                .hasMessage("文件不存在");
    }
}
