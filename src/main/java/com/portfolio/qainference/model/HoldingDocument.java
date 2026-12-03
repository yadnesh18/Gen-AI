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
 * MongoDB document for an investment holding record.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "holdings")
public class HoldingDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String holdingId;

    private String symbol;
    private String name;
    private String assetClass;
    private String marketCap;

    @Indexed
    private String owner;

    private LocalDate purchaseDate;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal marketValue;
    private BigDecimal costBasis;
    private BigDecimal annualReturnPct;
}
