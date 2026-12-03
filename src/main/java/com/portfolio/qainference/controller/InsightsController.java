package com.portfolio.qainference.controller;

import com.portfolio.qainference.dto.insights.InsightsRequest;
import com.portfolio.qainference.dto.insights.InsightsResponse;
import com.portfolio.qainference.service.FinancialInsightsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes AI-powered financial insights strictly grounded in deterministic backend calculations.
 */
@RestController
@RequestMapping("/api/v1/insights")
@RequiredArgsConstructor
@Tag(name = "Financial Insights", description = "Deterministic portfolio metrics paired with grounded AI interpretation")
public class InsightsController {

    private final FinancialInsightsService insightsService;

    @Operation(summary = "Analyze portfolio performance, allocation, mutual funds, and risk")
    @PostMapping(
            value = "/analyze",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<InsightsResponse> analyze(
            @RequestBody(required = false) InsightsRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        InsightsRequest effective = request != null ? request : new InsightsRequest();
        return ResponseEntity.ok(insightsService.analyze(effective, userId, userRole));
    }

    @Operation(summary = "Get portfolio insights for an authorized owner")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<InsightsResponse> getInsights(
            @RequestParam(required = false) String owner,
            @RequestParam(required = false, defaultValue = "ALL") String focusArea,
            @RequestParam(required = false, defaultValue = "true") boolean includeAiInterpretation,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        return ResponseEntity.ok(insightsService.analyze(
                InsightsRequest.builder()
                        .owner(owner)
                        .focusArea(focusArea)
                        .includeAiInterpretation(includeAiInterpretation)
                        .build(),
                userId,
                userRole));
    }
}
