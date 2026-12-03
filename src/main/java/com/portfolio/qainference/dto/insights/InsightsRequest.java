package com.portfolio.qainference.dto.insights;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Request for AI-powered financial insights grounded in deterministic portfolio metrics")
public class InsightsRequest {

    @Schema(example = "Alice")
    private String owner;

    @Builder.Default
    @Schema(example = "ALL", allowableValues = {"ALL", "PERFORMANCE", "ALLOCATION", "MUTUAL_FUNDS", "RISK", "HISTORICAL"})
    private String focusArea = "ALL";

    @Builder.Default
    private boolean includeAiInterpretation = true;
}
