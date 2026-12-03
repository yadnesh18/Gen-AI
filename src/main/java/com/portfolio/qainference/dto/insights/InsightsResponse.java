package com.portfolio.qainference.dto.insights;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Financial insights separating verified backend metrics from AI-written interpretation")
public class InsightsResponse {

    private String owner;
    private String focusArea;
    private Instant generatedAt;
    private Map<String, Object> factualMetrics;
    private List<InsightObservation> observations;
    private String aiInterpretation;
    private String disclaimer;
}
