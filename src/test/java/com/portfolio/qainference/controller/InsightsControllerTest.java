package com.portfolio.qainference.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.insights.InsightsRequest;
import com.portfolio.qainference.dto.insights.InsightsResponse;
import com.portfolio.qainference.service.FinancialInsightsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = InsightsController.class)
class InsightsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FinancialInsightsService insightsService;

    @Test
    void analyzeAndGetInsights_return200() throws Exception {
        InsightsResponse res = InsightsResponse.builder()
                .owner("Alice")
                .focusArea("ALL")
                .factualMetrics(Map.of("portfolioReturnPct", 19.29))
                .observations(List.of())
                .aiInterpretation("Summary text")
                .build();

        when(insightsService.analyze(any(), any(), any())).thenReturn(res);

        mockMvc.perform(post("/api/v1/insights/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(InsightsRequest.builder().owner("Alice").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner").value("Alice"));

        mockMvc.perform(get("/api/v1/insights").param("owner", "Alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiInterpretation").value("Summary text"));
    }
}
