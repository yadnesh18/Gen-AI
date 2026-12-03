package com.portfolio.qainference.controller;

import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.model.ConversationDocument;
import com.portfolio.qainference.service.ConversationalMemoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ConversationController.class)
class ConversationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ConversationalMemoryService memoryService;

    @Test
    void listAndGetSession_succeedForOwnerAndReturn403ForOtherUser() throws Exception {
        ConversationDocument doc = ConversationDocument.builder()
                .sessionId("sess-1")
                .userId("alice")
                .title("Portfolio check")
                .turns(List.of())
                .build();

        when(memoryService.listSessions("alice")).thenReturn(List.of(doc));
        when(memoryService.getSession("sess-1", "alice")).thenReturn(doc);
        when(memoryService.getSession("sess-1", "bob"))
                .thenThrow(new UnauthorizedAccessException("Forbidden"));

        mockMvc.perform(get("/api/v1/conversations").header("X-User-Id", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sessionId").value("sess-1"));

        mockMvc.perform(get("/api/v1/conversations/sess-1").header("X-User-Id", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("alice"));

        mockMvc.perform(get("/api/v1/conversations/sess-1").header("X-User-Id", "bob"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/conversations/sess-1").header("X-User-Id", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELETED"));
    }
}
