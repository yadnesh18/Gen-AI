package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Represents a single investment holding record managed by the Portfolio Service.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Portfolio holding record")
public class PortfolioHolding {

    @Schema(example = "HLD-101")
    private String holdingId;

    @Schema(example = "AAPL")
    private String symbol;

    @Schema(example = "Apple Inc.")
    private String name;

    @Schema(example = "Equity")
    private String assetClass;

    @Schema(example = "Large Cap")
    private String marketCap;

    @Schema(example = "Alice")
    private String owner;

    @Schema(example = "2024-03-15")
    private LocalDate purchaseDate;

    @Schema(example = "150")
    private BigDecimal quantity;

    @Schema(example = "215.50")
    private BigDecimal unitPrice;

    @Schema(example = "32325.00")
    private BigDecimal marketValue;

    @Schema(example = "27000.00")
    private BigDecimal costBasis;

    @Schema(example = "19.72")
    private BigDecimal annualReturnPct;
}
