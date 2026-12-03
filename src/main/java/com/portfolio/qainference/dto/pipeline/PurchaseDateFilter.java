package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured date filter extracted from a natural-language query.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Purchase date filter specification")
public class PurchaseDateFilter {

    @Schema(description = "Comparison operator", example = "AFTER", allowableValues = {"AFTER", "BEFORE", "ON", "BETWEEN"})
    private String operator;

    @Schema(description = "Inclusive or lower-bound ISO date (YYYY-MM-DD)", example = "2024-01-01")
    private String fromDate;

    @Schema(description = "Upper-bound ISO date (YYYY-MM-DD) for BEFORE or BETWEEN", example = "2024-12-31")
    private String toDate;

    @Schema(description = "Raw phrase matched in the query", example = "after 2024-01-01")
    private String rawExpression;
}
