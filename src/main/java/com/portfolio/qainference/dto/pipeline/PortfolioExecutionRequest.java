package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Stage 5 (Figure 7.5): Structured execution request generated from intent, entities, and filters.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Structured JSON execution request for the portfolio service")
public class PortfolioExecutionRequest {

    @Schema(example = "req-a1b2c3d4")
    private String requestId;

    @NotNull(message = "intent must not be null")
    @Schema(example = "GET_PORTFOLIO_VALUE")
    private PortfolioIntent intent;

    @Schema(description = "Entity constraints such as assetClass and marketCap")
    private Map<String, String> entities;

    @Schema(description = "Filter constraints such as purchaseDate and owner")
    private Map<String, Object> filters;

    @Builder.Default
    @Schema(example = "USD")
    private String currency = "USD";

    @Builder.Default
    @Schema(example = "true")
    private boolean includeBreakdown = true;
}
