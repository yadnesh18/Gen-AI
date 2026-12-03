package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.insights.InsightObservation;
import com.portfolio.qainference.dto.insights.InsightsRequest;
import com.portfolio.qainference.dto.insights.InsightsResponse;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioHolding;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Generates deterministic financial portfolio insights (performance, allocation,
 * mutual fund comparisons, historical trends, and concentration risk) and passes
 * ONLY verified backend figures to {@link LlmService} for plain-English interpretation.
 */
@Slf4j
@Service
public class FinancialInsightsService {

    private static final String INSIGHTS_SYSTEM_PROMPT = """
            You are a Wealth Management Financial Insights analyst.
            Explain ONLY the deterministic factualMetrics and observations provided.
            Do NOT calculate or invent new numbers, and do NOT give buy/sell stock recommendations.
            Structure your response with:
            1. Factual Performance & Allocation Summary
            2. Risk & Concentration Observations
            3. Key Takeaways
            """;

    private static final String DISCLAIMER =
            "All numerical metrics are computed deterministically by backend wealth services. AI interpretations are educational only and not personalized investment advice.";

    private final PortfolioService portfolioService;
    private final MutualFundService mutualFundService;
    private final PermissionValidator permissionValidator;
    private final LlmService llmService;
    private final ObjectMapper objectMapper;

    @Autowired
    public FinancialInsightsService(PortfolioService portfolioService,
                                    MutualFundService mutualFundService,
                                    PermissionValidator permissionValidator,
                                    @Autowired(required = false) LlmService llmService,
                                    ObjectMapper objectMapper) {
        this.portfolioService = portfolioService;
        this.mutualFundService = mutualFundService;
        this.permissionValidator = permissionValidator;
        this.llmService = llmService;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    /**
     * Computes deterministic metrics and optional AI interpretation for an authorized owner.
     */
    public InsightsResponse analyze(InsightsRequest request, String actorUsername, String actorRole) {
        String targetOwner = resolveOwner(request.getOwner(), actorUsername);
        permissionValidator.validate(actorUsername, actorRole, targetOwner, PortfolioIntent.PORTFOLIO_SUMMARY);

        Map<String, Object> filters = targetOwner != null ? Map.of("owner", targetOwner) : Map.of();
        PortfolioExecutionResult portfolio = portfolioService.execute(PortfolioExecutionRequest.builder()
                .requestId("ins-" + UUID.randomUUID().toString().substring(0, 8))
                .intent(PortfolioIntent.PORTFOLIO_SUMMARY)
                .entities(Map.of())
                .filters(filters)
                .currency("USD")
                .includeBreakdown(true)
                .build());

        List<MutualFundDocument> mutualFunds = mutualFundService.findMutualFunds(targetOwner, null);
        List<PortfolioSnapshotDocument> snapshots = portfolioService.getHistoricalSnapshots(targetOwner).stream()
                .sorted(Comparator.comparingInt(PortfolioSnapshotDocument::getYear).reversed())
                .toList();

        Map<String, Object> metrics = buildFactualMetrics(portfolio, mutualFunds, snapshots);
        List<InsightObservation> observations = buildObservations(portfolio, mutualFunds, snapshots);

        String aiInterpretation = generateInterpretation(request, metrics, observations, portfolio.getSummary());

        return InsightsResponse.builder()
                .owner(targetOwner != null ? targetOwner : "ALL")
                .focusArea(request.getFocusArea() != null ? request.getFocusArea() : "ALL")
                .generatedAt(Instant.now())
                .factualMetrics(metrics)
                .observations(observations)
                .aiInterpretation(aiInterpretation)
                .disclaimer(DISCLAIMER)
                .build();
    }

    private Map<String, Object> buildFactualMetrics(PortfolioExecutionResult portfolio,
                                                    List<MutualFundDocument> mutualFunds,
                                                    List<PortfolioSnapshotDocument> snapshots) {
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("totalHoldingsValue", portfolio.getTotalValue());
        metrics.put("totalCostBasis", portfolio.getTotalCostBasis());
        metrics.put("unrealizedGain", portfolio.getUnrealizedGain());
        metrics.put("portfolioReturnPct", portfolio.getReturnPct());
        metrics.put("holdingsCount", portfolio.getMatchedHoldingsCount());
        metrics.put("assetAllocationPct", portfolio.getBreakdownByAssetClass());

        portfolio.getHoldings().stream()
                .max(Comparator.comparing(PortfolioHolding::getAnnualReturnPct))
                .ifPresent(top -> metrics.put("topHoldingByReturn",
                        top.getSymbol() + " (" + top.getAnnualReturnPct() + "%)"));

        BigDecimal mfInvested = mutualFunds.stream()
                .map(MutualFundDocument::getInvestedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal mfCurrent = mutualFunds.stream()
                .map(MutualFundDocument::getCurrentValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal mfReturnPct = mfInvested.compareTo(BigDecimal.ZERO) > 0
                ? mfCurrent.subtract(mfInvested).multiply(BigDecimal.valueOf(100))
                .divide(mfInvested, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        metrics.put("mutualFundCount", mutualFunds.size());
        metrics.put("mutualFundTotalValue", mfCurrent);
        metrics.put("mutualFundInvested", mfInvested);
        metrics.put("mutualFundReturnPct", mfReturnPct);

        if (snapshots.size() >= 2) {
            PortfolioSnapshotDocument latest = snapshots.get(0);
            PortfolioSnapshotDocument prior = snapshots.get(1);
            BigDecimal delta = latest.getTotalValue().subtract(prior.getTotalValue()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal yoyPct = prior.getTotalValue().compareTo(BigDecimal.ZERO) > 0
                    ? delta.multiply(BigDecimal.valueOf(100)).divide(prior.getTotalValue(), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            metrics.put("yoySnapshotDelta", delta);
            metrics.put("yoySnapshotGrowthPct", yoyPct);
            metrics.put("yoyPeriod", prior.getYear() + " -> " + latest.getYear());
        }
        return metrics;
    }

    private List<InsightObservation> buildObservations(PortfolioExecutionResult portfolio,
                                                     List<MutualFundDocument> mutualFunds,
                                                     List<PortfolioSnapshotDocument> snapshots) {
        List<InsightObservation> obs = new ArrayList<>();

        if (portfolio.getReturnPct().compareTo(BigDecimal.ZERO) > 0) {
            obs.add(InsightObservation.builder()
                    .category("PERFORMANCE")
                    .severity("POSITIVE")
                    .title("Positive Unrealized Gain")
                    .factualDetail("Holdings generated +" + portfolio.getReturnPct() + "% ($"
                            + portfolio.getUnrealizedGain() + ") over cost basis.")
                    .build());
        }

        BigDecimal equityPct = portfolio.getBreakdownByAssetClass() != null
                ? portfolio.getBreakdownByAssetClass().getOrDefault("Equity", BigDecimal.ZERO)
                : BigDecimal.ZERO;
        if (equityPct.compareTo(new BigDecimal("65")) > 0) {
            obs.add(InsightObservation.builder()
                    .category("RISK")
                    .severity("WATCH")
                    .title("Equity Concentration Above 65%")
                    .factualDetail("Equities represent " + equityPct + "% of direct holdings market value.")
                    .build());
        }

        if (!mutualFunds.isEmpty()) {
            MutualFundDocument bestFund = mutualFunds.stream()
                    .max(Comparator.comparing(MutualFundDocument::getOneYearReturnPct))
                    .orElse(mutualFunds.get(0));
            obs.add(InsightObservation.builder()
                    .category("MUTUAL_FUNDS")
                    .severity("INFO")
                    .title("Top Mutual Fund Performer")
                    .factualDetail(bestFund.getFundName() + " leads with " + bestFund.getOneYearReturnPct()
                            + "% 1-year return and " + bestFund.getExpenseRatioPct() + "% expense ratio.")
                    .build());
        }

        if (snapshots.size() >= 2) {
            PortfolioSnapshotDocument latest = snapshots.get(0);
            PortfolioSnapshotDocument prior = snapshots.get(1);
            BigDecimal delta = latest.getTotalValue().subtract(prior.getTotalValue()).setScale(2, RoundingMode.HALF_UP);
            obs.add(InsightObservation.builder()
                    .category("HISTORICAL")
                    .severity(delta.compareTo(BigDecimal.ZERO) >= 0 ? "POSITIVE" : "WATCH")
                    .title("Year-over-Year Portfolio Trend")
                    .factualDetail("Portfolio moved from $" + prior.getTotalValue() + " (" + prior.getYear()
                            + ") to $" + latest.getTotalValue() + " (" + latest.getYear() + "), a change of $" + delta + ".")
                    .build());
        }
        return obs;
    }

    private String generateInterpretation(InsightsRequest request,
                                        Map<String, Object> metrics,
                                        List<InsightObservation> observations,
                                        String fallbackSummary) {
        if (request.isIncludeAiInterpretation() && llmService != null) {
            try {
                String payload = objectMapper.writeValueAsString(
                        Map.of("focusArea", request.getFocusArea(),
                                "factualMetrics", metrics,
                                "observations", observations));
                return llmService.generateText(INSIGHTS_SYSTEM_PROMPT, payload);
            } catch (Exception ex) {
                log.warn("LLM unavailable for insights generation; using deterministic summary: {}", ex.getMessage());
            }
        }
        return fallbackSummary;
    }

    private String resolveOwner(String explicitOwner, String actorUsername) {
        if (explicitOwner != null && !explicitOwner.isBlank()) {
            return explicitOwner.trim();
        }
        if (actorUsername != null && !actorUsername.isBlank()
                && !"advisor".equalsIgnoreCase(actorUsername)
                && !"admin".equalsIgnoreCase(actorUsername)) {
            return Character.toUpperCase(actorUsername.charAt(0)) + actorUsername.substring(1);
        }
        return null;
    }
}
