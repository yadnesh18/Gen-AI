package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Stage 4 (Figure 7.4): Filter extraction output (Purchase Date, Owner).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Filter extraction stage output")
public class ExtractedFilters {

    @Schema(description = "Extracted purchase date constraint, if present")
    private PurchaseDateFilter purchaseDate;

    @Schema(description = "Extracted portfolio owner name, if present", example = "Alice")
    private String owner;

    @Schema(description = "Structured list of extracted filters")
    private List<ExtractedItem> filters;
}
