package com.portfolio.qainference.dto.report;

import com.portfolio.qainference.dto.pipeline.PortfolioHolding;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PortfolioReportResponse {

    private String reportId;
    private String owner;
    private String title;
    private String periodLabel;
    private Instant generatedAt;
    private BigDecimal totalValue;
    private BigDecimal totalCostBasis;
    private BigDecimal unrealizedGain;
    private BigDecimal returnPct;
    private Map<String, BigDecimal> assetAllocationPct;
    private List<PortfolioHolding> holdings;
    private List<MutualFundDocument> mutualFunds;
    private List<PortfolioSnapshotDocument> historicalSnapshots;
    private List<String> keyHighlights;
    private String aiSummary;
    private String pdfDownloadUrl;
}
