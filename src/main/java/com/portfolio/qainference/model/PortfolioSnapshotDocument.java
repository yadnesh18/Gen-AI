package com.portfolio.qainference.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Historical yearly portfolio valuation snapshot for period-over-period comparisons.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "portfolio_snapshots")
public class PortfolioSnapshotDocument {

    @Id
    private String id;

    @Indexed
    private String owner;

    private int year;
    private LocalDate asOfDate;
    private BigDecimal totalValue;
    private BigDecimal costBasis;
    private BigDecimal annualReturnPct;
}
