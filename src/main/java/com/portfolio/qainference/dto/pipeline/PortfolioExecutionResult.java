package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Stage 6 (Figure 7.6): Portfolio service execution output.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Result produced by executing a structured portfolio request")
public class PortfolioExecutionResult {

    @Schema(example = "req-a1b2c3d4")
    private String requestId;

    @Schema(example = "SUCCESS")
    private String status;

    @Schema(example = "GET_PORTFOLIO_VALUE")
    private PortfolioIntent intent;

    @Schema(example = "2")
    private int matchedHoldingsCount;

    @Schema(example = "87325.00")
    private BigDecimal totalValue;

    @Schema(example = "74500.00")
    private BigDecimal totalCostBasis;

    @Schema(example = "12825.00")
    private BigDecimal unrealizedGain;

    @Schema(example = "17.21")
    private BigDecimal returnPct;

    @Schema(example = "USD")
    private String currency;

    @Schema(example = "Matched 2 holdings totaling $87,325.00 USD.")
    private String summary;

    @Schema(description = "Asset class allocation percentages or totals")
    private Map<String, BigDecimal> breakdownByAssetClass;

    @Schema(description = "Matched portfolio holding records")
    private List<PortfolioHolding> holdings;

    @Schema(example = "3")
    private long executionTimeMs;
}
