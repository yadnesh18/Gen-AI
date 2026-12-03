package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Stage 2 (Figure 7.2): Intent classification output with optional runner-up score
 * for ambiguity evaluation.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Intent classification stage output")
public class IntentClassificationResult {

    @Schema(example = "GET_PORTFOLIO_VALUE")
    private PortfolioIntent intent;

    @Schema(example = "0.96")
    private double confidence;

    @Schema(description = "Keywords/phrases from the normalized query that triggered the intent")
    private List<String> matchedKeywords;

    @Schema(example = "Matched valuation cue(s): [portfolio value, total]")
    private String rationale;

    @Schema(description = "Runner-up candidate intent if competing signals were detected")
    private PortfolioIntent secondaryIntent;

    @Schema(description = "Raw score of top intent vs runner-up intent")
    private double scoreMargin;
}
