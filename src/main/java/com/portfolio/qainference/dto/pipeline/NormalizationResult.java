package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Stage 1 (Figure 7.1): Text normalization output.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Text normalization stage output")
public class NormalizationResult {

    @Schema(example = "What's the TOTAL portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?!")
    private String originalQuery;

    @Schema(example = "what is the total portfolio value for large cap equity bought after 2024-01-01 owned by alice")
    private String normalizedQuery;

    @Schema(description = "Ordered list of normalization transformations applied")
    private List<String> appliedSteps;
}
