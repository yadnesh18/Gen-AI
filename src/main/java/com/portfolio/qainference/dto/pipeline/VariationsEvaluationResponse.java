package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Aggregate report for Figure 7.7: Ten Natural Language Variations.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Evaluation report across ten natural-language query variations")
public class VariationsEvaluationResponse {

    @Schema(example = "10")
    private int totalQueries;

    @Schema(example = "10")
    private int matchedCount;

    @Schema(example = "100.0")
    private double accuracyPercentage;

    private List<QueryVariationResult> variations;
}
