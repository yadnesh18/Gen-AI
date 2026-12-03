package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Single row in the Ten Natural Language Variations evaluation report (Figure 7.7).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Evaluation result for a single natural-language variation")
public class QueryVariationResult {

    @Schema(example = "1")
    private int id;

    @Schema(example = "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?")
    private String originalQuery;

    @Schema(example = "what is the total portfolio value for large cap equity bought after 2024-01-01 owned by alice")
    private String normalizedQuery;

    @Schema(example = "GET_PORTFOLIO_VALUE")
    private PortfolioIntent expectedIntent;

    @Schema(example = "GET_PORTFOLIO_VALUE")
    private PortfolioIntent predictedIntent;

    @Schema(example = "true")
    private boolean matched;

    @Schema(example = "0.96")
    private double confidence;

    private ExtractedEntities entities;
    private ExtractedFilters filters;
}
