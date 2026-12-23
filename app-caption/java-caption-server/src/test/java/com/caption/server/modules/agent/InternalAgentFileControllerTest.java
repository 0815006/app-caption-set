package com.caption.server.modules.agent;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.caption.server.config.AgentCoreProperties;
import com.caption.server.common.exception.GlobalExceptionHandler;
import com.caption.server.modules.agent.controller.InternalAgentFileController;
import com.caption.server.modules.ops.dto.AgentFileContentView;
import com.caption.server.modules.ops.service.OpsFileService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class InternalAgentFileControllerTest {
    @Test
    void requiresInternalTokenAndReturnsChunk() throws Exception {
        AgentCoreProperties props = new AgentCoreProperties("http://127.0.0.1:8100", "internal-secret", 1, 1);
        OpsFileService files = mock(OpsFileService.class);
        when(files.agentContent(7L, "default", 9L, 0, null))
                .thenReturn(new AgentFileContentView(9, "cpu.log", "text/plain", 1,
                        "CPU 88%", 0, 20000, 7, false, null, "sha256"));
        MockMvc mvc = MockMvcBuilders
                .standaloneSetup(new InternalAgentFileController(props, files))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/internal/agent/files/content").param("file_id", "9").param("offset", "0")
                        .header("X-Internal-Token", "wrong")
                        .header("X-User-Id", "7").header("X-Tenant-Id", "default"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/agent/files/content").param("file_id", "9").param("offset", "0")
                        .header("X-Internal-Token", "internal-secret")
                        .header("X-User-Id", "7").header("X-Tenant-Id", "default"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("CPU 88%"))
                .andExpect(jsonPath("$.fileId").value(9));
        verify(files).agentContent(7L, "default", 9L, 0, null);

        mvc.perform(get("/internal/agent/files/content").param("file_id", "9")
                        .header("X-Internal-Token", "internal-secret")
                        .header("X-User-Id", "not-a-number").header("X-Tenant-Id", "default"))
                .andExpect(status().isForbidden());
    }
}
