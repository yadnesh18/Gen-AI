package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.agent.ToolExecutionTrace;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.report.PortfolioReportResponse;
import com.portfolio.qainference.dto.report.ReportGenerateRequest;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.model.TransactionDocument;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controlled tool registry exposing only whitelisted, deterministic wealth backend
 * operations for agentic planning and execution.
 */
@Service
public class WealthToolRegistry {

    public static final Map<String, String> TOOL_CATALOG = new LinkedHashMap<>();

    static {
        TOOL_CATALOG.put("getPortfolioValue", "Retrieve current total portfolio market value and cost basis");
        TOOL_CATALOG.put("getPortfolioHoldings", "List current investment holdings with optional entity/filter constraints");
        TOOL_CATALOG.put("getPortfolioPerformance", "Compute unrealized gain and return percentage across holdings");
        TOOL_CATALOG.put("getAssetAllocation", "Compute asset class percentage allocation breakdown");
        TOOL_CATALOG.put("getMutualFundDetails", "Retrieve mutual fund holdings, NAVs, and expense ratios");
        TOOL_CATALOG.put("compareMutualFunds", "Compare mutual fund 1-year and 3-year returns and aggregate value");
        TOOL_CATALOG.put("getTransactionHistory", "Retrieve chronological buy/sell/SIP transaction records");
        TOOL_CATALOG.put("compareHistoricalPerformance", "Compare historical yearly portfolio snapshots and YoY growth");
        TOOL_CATALOG.put("generatePerformanceReport", "Generate a downloadable PDF portfolio performance report");
    }

    private final PortfolioService portfolioService;
    private final MutualFundService mutualFundService;
    private final TransactionService transactionService;
    private final ReportGenerationService reportGenerationService;

    public WealthToolRegistry(PortfolioService portfolioService,
                              MutualFundService mutualFundService,
                              TransactionService transactionService) {
        this(portfolioService, mutualFundService, transactionService, null);
    }

    @Autowired
    public WealthToolRegistry(PortfolioService portfolioService,
                              MutualFundService mutualFundService,
                              TransactionService transactionService,
                              @Autowired(required = false) ReportGenerationService reportGenerationService) {
        this.portfolioService = portfolioService;
        this.mutualFundService = mutualFundService;
        this.transactionService = transactionService;
        this.reportGenerationService = reportGenerationService;
    }

    /**
     * Returns true only if {@code toolName} is in the approved backend whitelist.
     */
    public boolean isAllowed(String toolName) {
        return toolName != null && TOOL_CATALOG.containsKey(toolName);
    }

    /**
     * Executes a validated backend tool and records deterministic results into {@code verifiedMetrics}.
     */
    public ToolExecutionTrace executeTool(int stepNumber,
                                        String toolName,
                                        String targetOwner,
                                        Map<String, Object> parameters,
                                        Map<String, Object> verifiedMetrics) {
        long startNanos = System.nanoTime();

        if (!isAllowed(toolName)) {
            return ToolExecutionTrace.builder()
                    .stepNumber(stepNumber)
                    .toolName(toolName)
                    .validated(false)
                    .status("REJECTED")
                    .executionTimeMs(0L)
                    .summary("Blocked unapproved tool call: " + toolName)
                    .build();
        }

        Object data;
        String summary;
        String assetClass = parameters != null && parameters.get("assetClass") != null
                ? String.valueOf(parameters.get("assetClass"))
                : null;

        switch (toolName) {
            case "getPortfolioValue", "getPortfolioHoldings", "getPortfolioPerformance", "getAssetAllocation" -> {
                PortfolioIntent intent = mapToolToIntent(toolName);
                PortfolioExecutionRequest req = buildExecutionRequest(intent, targetOwner, assetClass, parameters);
                PortfolioExecutionResult res = portfolioService.execute(req);
                data = res;
                summary = res.getSummary();
                verifiedMetrics.put("portfolioTotalValue", res.getTotalValue());
                verifiedMetrics.put("portfolioCostBasis", res.getTotalCostBasis());
                verifiedMetrics.put("portfolioUnrealizedGain", res.getUnrealizedGain());
                verifiedMetrics.put("portfolioReturnPct", res.getReturnPct());
                verifiedMetrics.put("matchedHoldingsCount", res.getMatchedHoldingsCount());
                verifiedMetrics.put("assetAllocationPct", res.getBreakdownByAssetClass());
            }
            case "getMutualFundDetails" -> {
                List<MutualFundDocument> funds = mutualFundService.findMutualFunds(targetOwner, assetClass);
                data = funds;
                summary = String.format("Retrieved %d mutual fund position(s).", funds.size());
                verifiedMetrics.put("mutualFundCount", funds.size());
            }
            case "compareMutualFunds" -> {
                List<MutualFundDocument> funds = mutualFundService.findMutualFunds(targetOwner, assetClass);
                Map<String, Object> comparison = computeMutualFundComparison(funds);
                data = comparison;
                summary = String.format("Compared %d mutual fund(s): aggregate return %s%%.",
                        funds.size(), comparison.get("aggregateReturnPct"));
                verifiedMetrics.put("mutualFundComparison", comparison);
            }
            case "getTransactionHistory" -> {
                List<TransactionDocument> txns = transactionService.findTransactions(targetOwner);
                data = txns;
                summary = String.format("Retrieved %d transaction record(s).", txns.size());
                verifiedMetrics.put("transactionCount", txns.size());
            }
            case "compareHistoricalPerformance" -> {
                List<PortfolioSnapshotDocument> snapshots = portfolioService.getHistoricalSnapshots(targetOwner);
                Map<String, Object> yoy = computeHistoricalComparison(snapshots);
                data = yoy;
                summary = String.format("Evaluated %d historical snapshot(s).", snapshots.size());
                verifiedMetrics.put("historicalComparison", yoy);
            }
            case "generatePerformanceReport" -> {
                if (reportGenerationService != null) {
                    PortfolioReportResponse report = reportGenerationService.generateReport(
                            ReportGenerateRequest.builder()
                                    .owner(targetOwner)
                                    .periodLabel("Last 12 Months")
                                    .includeAiSummary(false)
                                    .build(),
                            null, null);
                    data = report;
                    summary = "Generated downloadable performance report " + report.getReportId();
                    verifiedMetrics.put("generatedReportId", report.getReportId());
                    verifiedMetrics.put("pdfDownloadUrl", report.getPdfDownloadUrl());
                } else {
                    data = Map.of("status", "REPORT_SERVICE_UNAVAILABLE");
                    summary = "Report generation service not wired in current context.";
                }
            }
            default -> throw new IllegalStateException("Unexpected tool: " + toolName);
        }

        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
        return ToolExecutionTrace.builder()
                .stepNumber(stepNumber)
                .toolName(toolName)
                .validated(true)
                .status("COMPLETED")
                .executionTimeMs(elapsedMs)
                .summary(summary)
                .data(data)
                .build();
    }

    private PortfolioIntent mapToolToIntent(String toolName) {
        return switch (toolName) {
            case "getPortfolioValue" -> PortfolioIntent.GET_PORTFOLIO_VALUE;
            case "getPortfolioHoldings" -> PortfolioIntent.GET_PORTFOLIO_HOLDINGS;
            case "getPortfolioPerformance" -> PortfolioIntent.GET_PORTFOLIO_PERFORMANCE;
            case "getAssetAllocation" -> PortfolioIntent.GET_ASSET_ALLOCATION;
            default -> PortfolioIntent.PORTFOLIO_SUMMARY;
        };
    }

    private PortfolioExecutionRequest buildExecutionRequest(PortfolioIntent intent,
                                                            String owner,
                                                            String assetClass,
                                                            Map<String, Object> params) {
        Map<String, String> entities = new LinkedHashMap<>();
        if (assetClass != null && !assetClass.isBlank()) {
            entities.put("assetClass", assetClass);
        }
        if (params != null && params.get("marketCap") != null) {
            entities.put("marketCap", String.valueOf(params.get("marketCap")));
        }

        Map<String, Object> filters = new LinkedHashMap<>();
        if (owner != null && !owner.isBlank()) {
            filters.put("owner", owner);
        }
        return PortfolioExecutionRequest.builder()
                .requestId("req-" + UUID.randomUUID().toString().substring(0, 8))
                .intent(intent)
                .entities(entities)
                .filters(filters)
                .currency("USD")
                .includeBreakdown(true)
                .build();
    }

    private Map<String, Object> computeMutualFundComparison(List<MutualFundDocument> funds) {
        BigDecimal invested = funds.stream()
                .map(MutualFundDocument::getInvestedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal current = funds.stream()
                .map(MutualFundDocument::getCurrentValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal gain = current.subtract(invested).setScale(2, RoundingMode.HALF_UP);
        BigDecimal returnPct = invested.compareTo(BigDecimal.ZERO) > 0
                ? gain.multiply(BigDecimal.valueOf(100)).divide(invested, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        MutualFundDocument topFund = funds.stream()
                .max(Comparator.comparing(MutualFundDocument::getOneYearReturnPct))
                .orElse(null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fundCount", funds.size());
        result.put("totalInvested", invested);
        result.put("totalCurrentValue", current);
        result.put("netGain", gain);
        result.put("aggregateReturnPct", returnPct);
        if (topFund != null) {
            result.put("topPerformingFund", topFund.getFundName() + " (" + topFund.getOneYearReturnPct() + "% 1Y)");
        }
        result.put("funds", funds);
        return result;
    }

    private Map<String, Object> computeHistoricalComparison(List<PortfolioSnapshotDocument> snapshots) {
        List<PortfolioSnapshotDocument> sorted = snapshots.stream()
                .sorted(Comparator.comparingInt(PortfolioSnapshotDocument::getYear).reversed())
                .toList();

        Map<String, Object> comparison = new LinkedHashMap<>();
        comparison.put("snapshots", sorted);
        if (sorted.size() >= 2) {
            PortfolioSnapshotDocument latest = sorted.get(0);
            PortfolioSnapshotDocument prior = sorted.get(1);
            BigDecimal delta = latest.getTotalValue().subtract(prior.getTotalValue()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal deltaPct = prior.getTotalValue().compareTo(BigDecimal.ZERO) > 0
                    ? delta.multiply(BigDecimal.valueOf(100)).divide(prior.getTotalValue(), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            comparison.put("latestYear", latest.getYear());
            comparison.put("priorYear", prior.getYear());
            comparison.put("yoyValueDelta", delta);
            comparison.put("yoyGrowthPct", deltaPct);
        }
        return comparison;
    }
}
