package com.portfolio.qainference.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.NormalizationResult;
import com.portfolio.qainference.dto.pipeline.PipelineExecutionResponse;
import com.portfolio.qainference.dto.pipeline.PipelineQueryRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.VariationsEvaluationResponse;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.service.MutualFundService;
import com.portfolio.qainference.service.PermissionValidator;
import com.portfolio.qainference.service.PortfolioPipelineService;
import com.portfolio.qainference.service.PortfolioService;
import com.portfolio.qainference.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PortfolioPipelineController.class)
class PortfolioPipelineControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PortfolioPipelineService pipelineService;

    @MockitoBean
    private PortfolioService portfolioService;

    @MockitoBean
    private MutualFundService mutualFundService;

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private PermissionValidator permissionValidator;

    @Test
    void runPipeline_returns200WithAllStages() throws Exception {
        PipelineExecutionResponse mockResponse = PipelineExecutionResponse.builder()
                .normalization(NormalizationResult.builder()
                        .originalQuery("What's Alice's Large-Cap Equity value?")
                        .normalizedQuery("what is alice's large cap equity value")
                        .appliedSteps(List.of("Converted text to lowercase"))
                        .build())
                .intentClassification(IntentClassificationResult.builder()
                        .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                        .confidence(0.92)
                        .matchedKeywords(List.of("value"))
                        .build())
                .entityExtraction(ExtractedEntities.builder()
                        .assetClass("Equity")
                        .marketCap("Large Cap")
                        .entities(List.of())
                        .build())
                .filterExtraction(ExtractedFilters.builder()
                        .owner("Alice")
                        .filters(List.of())
                        .build())
                .structuredRequest(PortfolioExecutionRequest.builder()
                        .requestId("req-12345678")
                        .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                        .entities(Map.of("assetClass", "Equity", "marketCap", "Large Cap"))
                        .filters(Map.of("owner", "Alice"))
                        .build())
                .executionResult(PortfolioExecutionResult.builder()
                        .requestId("req-12345678")
                        .status("SUCCESS")
                        .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                        .matchedHoldingsCount(3)
                        .totalValue(new BigDecimal("114325.00"))
                        .currency("USD")
                        .build())
                .build();

        when(pipelineService.runPipeline(anyString(), anyBoolean())).thenReturn(mockResponse);

        PipelineQueryRequest request = new PipelineQueryRequest("What's Alice's Large-Cap Equity value?", false);

        mockMvc.perform(post("/api/v1/portfolio/pipeline")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intentClassification.intent").value("GET_PORTFOLIO_VALUE"))
                .andExpect(jsonPath("$.entityExtraction.assetClass").value("Equity"))
                .andExpect(jsonPath("$.entityExtraction.marketCap").value("Large Cap"))
                .andExpect(jsonPath("$.filterExtraction.owner").value("Alice"))
                .andExpect(jsonPath("$.executionResult.status").value("SUCCESS"));
    }

    @Test
    void runPipeline_returns400_whenQueryIsBlank() throws Exception {
        PipelineQueryRequest request = new PipelineQueryRequest("   ", false);

        mockMvc.perform(post("/api/v1/portfolio/pipeline")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void executeRequest_returns200WithPortfolioResult() throws Exception {
        PortfolioExecutionResult mockResult = PortfolioExecutionResult.builder()
                .requestId("req-abc123")
                .status("SUCCESS")
                .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                .matchedHoldingsCount(2)
                .totalValue(new BigDecimal("87325.00"))
                .currency("USD")
                .build();

        when(portfolioService.execute(any(PortfolioExecutionRequest.class))).thenReturn(mockResult);

        PortfolioExecutionRequest request = PortfolioExecutionRequest.builder()
                .requestId("req-abc123")
                .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                .entities(Map.of("assetClass", "Equity"))
                .filters(Map.of("owner", "Alice"))
                .build();

        mockMvc.perform(post("/api/v1/portfolio/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.totalValue").value(87325.00));
    }

    @Test
    void evaluateVariations_returns200WithTenQueries() throws Exception {
        VariationsEvaluationResponse report = VariationsEvaluationResponse.builder()
                .totalQueries(10)
                .matchedCount(10)
                .accuracyPercentage(100.0)
                .variations(List.of())
                .build();

        when(pipelineService.evaluateTenVariations()).thenReturn(report);

        mockMvc.perform(get("/api/v1/portfolio/variations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQueries").value(10))
                .andExpect(jsonPath("$.matchedCount").value(10))
                .andExpect(jsonPath("$.accuracyPercentage").value(100.0));
    }

    @Test
    void runPipeline_returns403_whenUserAccessesAnotherOwnersPortfolio() throws Exception {
        when(pipelineService.runPipeline(anyString(), anyBoolean(), anyString(), anyString()))
                .thenThrow(new UnauthorizedAccessException("User bob is not authorized to access portfolio owned by Alice"));

        PipelineQueryRequest request = new PipelineQueryRequest("What is Alice's portfolio value?", false);

        mockMvc.perform(post("/api/v1/portfolio/pipeline")
                        .header("X-User-Id", "bob")
                        .header("X-User-Role", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }
}
