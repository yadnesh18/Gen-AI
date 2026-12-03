package com.portfolio.qainference.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.rag.DocumentCitation;
import com.portfolio.qainference.dto.rag.DocumentUploadTextRequest;
import com.portfolio.qainference.dto.rag.RagQueryRequest;
import com.portfolio.qainference.dto.rag.RagQueryResponse;
import com.portfolio.qainference.model.KnowledgeDocument;
import com.portfolio.qainference.service.DocumentIngestionService;
import com.portfolio.qainference.service.RagService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RagController.class)
class RagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DocumentIngestionService ingestionService;

    @MockitoBean
    private RagService ragService;

    @Test
    void ingestAndListDocuments_workCleanly() throws Exception {
        KnowledgeDocument doc = KnowledgeDocument.builder()
                .documentId("doc-123")
                .title("Policy Doc")
                .category("POLICY")
                .chunkCount(2)
                .build();

        when(ingestionService.ingestText(any(), any(), any(), any(), any(), any(), any())).thenReturn(doc);
        when(ingestionService.listAccessibleDocuments(any(), any())).thenReturn(List.of(doc));

        DocumentUploadTextRequest req = DocumentUploadTextRequest.builder()
                .title("Policy Doc")
                .category("POLICY")
                .content("Portfolio rebalancing triggers at 5% drift.")
                .build();

        mockMvc.perform(post("/api/v1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").value("doc-123"));

        mockMvc.perform(get("/api/v1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Policy Doc"));
    }

    @Test
    void askRagQuestion_returnsGroundedCitations() throws Exception {
        RagQueryResponse mockRes = RagQueryResponse.builder()
                .question("When is rebalancing triggered?")
                .answer("At 5% drift [Policy Doc | Chunk 1].")
                .grounded(true)
                .informationAvailable(true)
                .citations(List.of(DocumentCitation.builder()
                        .documentId("doc-123")
                        .documentTitle("Policy Doc")
                        .chunkIndex(1)
                        .score(0.85)
                        .excerpt("Rebalancing is triggered at 5% drift.")
                        .build()))
                .build();

        when(ragService.answerQuestion(anyString(), anyInt(), any(), any())).thenReturn(mockRes);

        mockMvc.perform(post("/api/v1/rag/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RagQueryRequest("When is rebalancing triggered?", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.citations[0].documentTitle").value("Policy Doc"));
    }
}
