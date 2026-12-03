package com.portfolio.qainference.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * MongoDB document persisting generated portfolio performance report metadata and metrics.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "reports")
public class ReportDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String reportId;

    @Indexed
    private String owner;

    private String title;
    private String periodLabel;
    private Instant generatedAt;
    private String generatedBy;
    private BigDecimal totalValue;
    private BigDecimal totalCostBasis;
    private BigDecimal unrealizedGain;
    private BigDecimal returnPct;
    private Map<String, BigDecimal> assetAllocationPct;
    private List<String> keyHighlights;
    private String aiSummary;
    private String pdfDownloadUrl;
}
