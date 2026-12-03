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
 * MongoDB document representing a mutual fund position.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "mutual_funds")
public class MutualFundDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String fundCode;

    private String fundName;
    private String category;
    private String assetClass;
    private String riskRating;

    @Indexed
    private String owner;

    private BigDecimal nav;
    private BigDecimal expenseRatioPct;
    private BigDecimal oneYearReturnPct;
    private BigDecimal threeYearCagrPct;
    private BigDecimal investedAmount;
    private BigDecimal currentValue;
    private LocalDate purchaseDate;
}
