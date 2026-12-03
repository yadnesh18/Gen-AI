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
 * MongoDB document representing a portfolio buy/sell/SIP/dividend transaction.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "transactions")
public class TransactionDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String transactionId;

    @Indexed
    private String owner;

    private String symbol;
    private String assetType;
    private String transactionType;
    private BigDecimal quantity;
    private BigDecimal price;
    private BigDecimal amount;
    private LocalDate transactionDate;
    private String notes;
}
