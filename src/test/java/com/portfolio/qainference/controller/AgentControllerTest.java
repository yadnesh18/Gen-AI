package com.portfolio.qainference.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.agent.AgentQueryRequest;
import com.portfolio.qainference.dto.agent.AgentQueryResponse;
import com.portfolio.qainference.dto.agent.AgentToolPlan;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.service.AgentOrchestrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AgentController.class)
class AgentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AgentOrchestrationService orchestrationService;

    @Test
    void runAgentQuery_returns200WithTracesAndVerifiedMetrics() throws Exception {
        AgentQueryResponse mockResponse = AgentQueryResponse.builder()
                .requestId("agt-123456")
                .status("SUCCESS")
                .actor("alice")
                .targetOwner("Alice")
                .plan(AgentToolPlan.builder().goal("Compare funds").plannerSource("DETERMINISTIC_PLANNER").toolCalls(List.of()).build())
                .traces(List.of())
                .verifiedMetrics(Map.of("portfolioTotalValue", 159965.00))
                .aiExplanation("Alice's portfolio totals $159,965.00.")
                .build();

        when(orchestrationService.executeAgentQuery(any(), any(), any())).thenReturn(mockResponse);

        AgentQueryRequest req = AgentQueryRequest.builder()
                .query("Compare my mutual fund investments over the last year")
                .owner("Alice")
                .build();

        mockMvc.perform(post("/api/v1/agent/query")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.targetOwner").value("Alice"));
    }

    @Test
    void runAgentQuery_returns403_whenUnauthorized() throws Exception {
        when(orchestrationService.executeAgentQuery(any(), anyString(), anyString()))
                .thenThrow(new UnauthorizedAccessException("Forbidden"));

        AgentQueryRequest req = AgentQueryRequest.builder()
                .query("Show Bob's portfolio")
                .owner("Bob")
                .build();

        mockMvc.perform(post("/api/v1/agent/query")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void listApprovedTools_returnsToolCatalog() throws Exception {
        mockMvc.perform(get("/api/v1/agent/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compareMutualFunds").exists())
                .andExpect(jsonPath("$.compareHistoricalPerformance").exists());
    }
}
