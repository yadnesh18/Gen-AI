package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioHolding;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.model.HoldingDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.repository.HoldingRepository;
import com.portfolio.qainference.repository.PortfolioSnapshotRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Stage 6 (Figure 7.6): Executes structured portfolio queries against MongoDB holdings
 * (falling back transparently to deterministic seed holdings when offline).
 */
@Slf4j
@Service
public class PortfolioService {

    public static final List<PortfolioHolding> SEED_HOLDINGS = List.of(
            holding("HLD-101", "AAPL", "Apple Inc.", "Equity", "Large Cap", "Alice",
                    LocalDate.of(2024, 3, 15), "150", "215.50", "27000.00", "19.72"),
            holding("HLD-102", "MSFT", "Microsoft Corp.", "Equity", "Large Cap", "Alice",
                    LocalDate.of(2024, 6, 10), "125", "440.00", "47500.00", "15.79"),
            holding("HLD-103", "NVDA", "NVIDIA Corp.", "Equity", "Large Cap", "Alice",
                    LocalDate.of(2023, 8, 22), "200", "135.00", "18000.00", "50.00"),
            holding("HLD-104", "DECK", "Deckers Outdoor", "Equity", "Mid Cap", "Alice",
                    LocalDate.of(2024, 4, 5), "80", "185.00", "12400.00", "19.35"),
            holding("HLD-105", "AGG", "iShares Core U.S. Aggregate Bond ETF", "Fixed Income", "Large Cap", "Alice",
                    LocalDate.of(2024, 2, 1), "300", "98.50", "29000.00", "1.90"),
            holding("HLD-106", "VOO", "Vanguard S&P 500 ETF", "ETF", "Large Cap", "Bob",
                    LocalDate.of(2024, 5, 18), "90", "510.00", "40500.00", "13.33"),
            holding("HLD-107", "CROX", "Crocs Inc.", "Equity", "Small Cap", "Bob",
                    LocalDate.of(2024, 7, 12), "140", "115.00", "14500.00", "11.03"),
            holding("HLD-108", "GOOGL", "Alphabet Inc.", "Equity", "Large Cap", "John Doe",
                    LocalDate.of(2024, 1, 20), "180", "178.00", "26500.00", "20.91"),
            holding("HLD-109", "UST10Y", "US Treasury 10Y Note", "Fixed Income", "Large Cap", "John Doe",
                    LocalDate.of(2023, 11, 8), "250", "96.00", "23500.00", "2.13"),
            holding("HLD-110", "BIL", "SPDR Bloomberg 1-3 Month T-Bill", "Cash", "Large Cap", "Sarah",
                    LocalDate.of(2024, 9, 1), "400", "91.50", "36500.00", "0.27")
    );

    private static final List<PortfolioSnapshotDocument> SEED_SNAPSHOTS = List.of(
            PortfolioSnapshotDocument.builder().owner("Alice").year(2025).asOfDate(LocalDate.of(2025, 12, 31))
                    .totalValue(new BigDecimal("142500.00")).costBasis(new BigDecimal("118000.00")).annualReturnPct(new BigDecimal("20.76")).build(),
            PortfolioSnapshotDocument.builder().owner("Alice").year(2024).asOfDate(LocalDate.of(2024, 12, 31))
                    .totalValue(new BigDecimal("119200.00")).costBasis(new BigDecimal("104000.00")).annualReturnPct(new BigDecimal("14.62")).build(),
            PortfolioSnapshotDocument.builder().owner("Bob").year(2025).asOfDate(LocalDate.of(2025, 12, 31))
                    .totalValue(new BigDecimal("62000.00")).costBasis(new BigDecimal("55000.00")).annualReturnPct(new BigDecimal("12.73")).build()
    );

    private final HoldingRepository holdingRepository;
    private final PortfolioSnapshotRepository snapshotRepository;

    public PortfolioService() {
        this.holdingRepository = null;
        this.snapshotRepository = null;
    }

    @Autowired
    public PortfolioService(ObjectProvider<HoldingRepository> holdingRepositoryProvider,
                            ObjectProvider<PortfolioSnapshotRepository> snapshotRepositoryProvider) {
        this.holdingRepository = holdingRepositoryProvider.getIfAvailable();
        this.snapshotRepository = snapshotRepositoryProvider.getIfAvailable();
    }

    /**
     * Filters portfolio holdings and computes metrics matching the structured request.
     */
    public PortfolioExecutionResult execute(PortfolioExecutionRequest request) {
        long startNanos = System.nanoTime();

        List<PortfolioHolding> source = loadHoldings();
        List<PortfolioHolding> matched = source.stream()
                .filter(h -> matchesEntities(h, request.getEntities()))
                .filter(h -> matchesFilters(h, request.getFilters()))
                .toList();

        BigDecimal totalValue = matched.stream()
                .map(PortfolioHolding::getMarketValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalCost = matched.stream()
                .map(PortfolioHolding::getCostBasis)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal unrealizedGain = totalValue.subtract(totalCost).setScale(2, RoundingMode.HALF_UP);
        BigDecimal returnPct = totalCost.compareTo(BigDecimal.ZERO) > 0
                ? unrealizedGain.multiply(BigDecimal.valueOf(100))
                        .divide(totalCost, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Map<String, BigDecimal> breakdown = computeAssetClassBreakdown(matched, totalValue);
        String summary = buildSummary(request.getIntent(), matched.size(), totalValue, unrealizedGain, returnPct, request.getCurrency());
        long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);

        return PortfolioExecutionResult.builder()
                .requestId(request.getRequestId())
                .status("SUCCESS")
                .intent(request.getIntent())
                .matchedHoldingsCount(matched.size())
                .totalValue(totalValue)
                .totalCostBasis(totalCost)
                .unrealizedGain(unrealizedGain)
                .returnPct(returnPct)
                .currency(request.getCurrency())
                .summary(summary)
                .breakdownByAssetClass(breakdown)
                .holdings(matched)
                .executionTimeMs(elapsedMs)
                .build();
    }

    /**
     * Returns historical yearly portfolio snapshots optionally filtered by owner.
     */
    public List<PortfolioSnapshotDocument> getHistoricalSnapshots(String owner) {
        List<PortfolioSnapshotDocument> all = loadSnapshots();
        return all.stream()
                .filter(s -> owner == null || owner.isBlank() || s.getOwner().equalsIgnoreCase(owner))
                .toList();
    }

    private List<PortfolioHolding> loadHoldings() {
        if (holdingRepository != null) {
            try {
                List<HoldingDocument> docs = holdingRepository.findAll();
                if (!docs.isEmpty()) {
                    return docs.stream().map(this::toHolding).toList();
                }
            } catch (Exception ex) {
                log.debug("MongoDB holdings query failed; using seed fallback: {}", ex.getMessage());
            }
        }
        return SEED_HOLDINGS;
    }

    private List<PortfolioSnapshotDocument> loadSnapshots() {
        if (snapshotRepository != null) {
            try {
                List<PortfolioSnapshotDocument> docs = snapshotRepository.findAll();
                if (!docs.isEmpty()) {
                    return docs;
                }
            } catch (Exception ex) {
                log.debug("MongoDB snapshot query failed; using seed fallback: {}", ex.getMessage());
            }
        }
        return SEED_SNAPSHOTS;
    }

    private PortfolioHolding toHolding(HoldingDocument doc) {
        return PortfolioHolding.builder()
                .holdingId(doc.getHoldingId())
                .symbol(doc.getSymbol())
                .name(doc.getName())
                .assetClass(doc.getAssetClass())
                .marketCap(doc.getMarketCap())
                .owner(doc.getOwner())
                .purchaseDate(doc.getPurchaseDate())
                .quantity(doc.getQuantity())
                .unitPrice(doc.getUnitPrice())
                .marketValue(doc.getMarketValue())
                .costBasis(doc.getCostBasis())
                .annualReturnPct(doc.getAnnualReturnPct())
                .build();
    }

    private boolean matchesEntities(PortfolioHolding holding, Map<String, String> entities) {
        if (entities == null || entities.isEmpty()) {
            return true;
        }
        String assetClass = entities.get("assetClass");
        if (assetClass != null && !holding.getAssetClass().equalsIgnoreCase(assetClass)) {
            return false;
        }
        String marketCap = entities.get("marketCap");
        if (marketCap != null && !holding.getMarketCap().equalsIgnoreCase(marketCap)) {
            return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private boolean matchesFilters(PortfolioHolding holding, Map<String, Object> filters) {
        if (filters == null || filters.isEmpty()) {
            return true;
        }
        Object ownerObj = filters.get("owner");
        if (ownerObj instanceof String owner && !holding.getOwner().equalsIgnoreCase(owner)) {
            return false;
        }
        Object dateObj = filters.get("purchaseDate");
        if (dateObj instanceof Map<?, ?> dateMap) {
            return matchesDateFilter(holding.getPurchaseDate(), (Map<String, Object>) dateMap);
        }
        return true;
    }

    private boolean matchesDateFilter(LocalDate purchaseDate, Map<String, Object> dateMap) {
        String operator = String.valueOf(dateMap.getOrDefault("operator", "AFTER"));
        LocalDate from = dateMap.get("from") != null ? LocalDate.parse(String.valueOf(dateMap.get("from"))) : null;
        LocalDate to = dateMap.get("to") != null ? LocalDate.parse(String.valueOf(dateMap.get("to"))) : null;

        return switch (operator) {
            case "AFTER" -> from == null || purchaseDate.isAfter(from);
            case "BEFORE" -> to == null || purchaseDate.isBefore(to);
            case "ON" -> from == null || purchaseDate.isEqual(from);
            case "BETWEEN" -> (from == null || !purchaseDate.isBefore(from))
                    && (to == null || !purchaseDate.isAfter(to));
            default -> true;
        };
    }

    private Map<String, BigDecimal> computeAssetClassBreakdown(List<PortfolioHolding> holdings, BigDecimal totalValue) {
        Map<String, BigDecimal> totalsByClass = new LinkedHashMap<>();
        for (PortfolioHolding holding : holdings) {
            totalsByClass.merge(holding.getAssetClass(), holding.getMarketValue(), BigDecimal::add);
        }
        Map<String, BigDecimal> percentages = new LinkedHashMap<>();
        if (totalValue.compareTo(BigDecimal.ZERO) <= 0) {
            return percentages;
        }
        for (Map.Entry<String, BigDecimal> entry : totalsByClass.entrySet()) {
            BigDecimal pct = entry.getValue()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(totalValue, 2, RoundingMode.HALF_UP);
            percentages.put(entry.getKey(), pct);
        }
        return percentages;
    }

    private String buildSummary(PortfolioIntent intent,
                                int count,
                                BigDecimal totalValue,
                                BigDecimal unrealizedGain,
                                BigDecimal returnPct,
                                String currency) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.US);
        String formattedTotal = nf.format(totalValue);
        String formattedGain = nf.format(unrealizedGain);

        if (count == 0) {
            return "No portfolio holdings matched the requested entities and filters.";
        }
        return switch (intent) {
            case GET_PORTFOLIO_VALUE -> String.format(
                    "Matched %d holding(s) with total market value of %s %s.",
                    count, formattedTotal, currency);
            case PORTFOLIO_SUMMARY -> String.format(
                    "Portfolio summary across %d holding(s): total value %s %s, unrealized gain %s (%s%%).",
                    count, formattedTotal, currency, formattedGain, returnPct.toPlainString());
            case GET_PORTFOLIO_HOLDINGS -> String.format(
                    "Retrieved %d matching portfolio holding(s) totaling %s %s.",
                    count, formattedTotal, currency);
            case GET_PORTFOLIO_PERFORMANCE, INVESTMENT_RETURNS -> String.format(
                    "Matched %d holding(s): unrealized gain of %s %s (%s%% return).",
                    count, formattedGain, currency, returnPct.toPlainString());
            case GET_ASSET_ALLOCATION -> String.format(
                    "Computed asset allocation across %d matching holding(s) totaling %s %s.",
                    count, formattedTotal, currency);
            case GET_PORTFOLIO_RISK -> String.format(
                    "Evaluated risk profile across %d matching holding(s) totaling %s %s.",
                    count, formattedTotal, currency);
            case MUTUAL_FUND_DETAILS -> String.format(
                    "Evaluated mutual fund portfolio context alongside %d holding(s).", count);
            case TRANSACTION_HISTORY -> String.format(
                    "Retrieved transaction context across %d holding(s).", count);
            case UNKNOWN -> String.format(
                    "Executed fallback portfolio lookup across %d holding(s) totaling %s %s.",
                    count, formattedTotal, currency);
        };
    }

    private static PortfolioHolding holding(String id,
                                            String symbol,
                                            String name,
                                            String assetClass,
                                            String marketCap,
                                            String owner,
                                            LocalDate purchaseDate,
                                            String quantity,
                                            String unitPrice,
                                            String costBasis,
                                            String annualReturnPct) {
        BigDecimal qty = new BigDecimal(quantity);
        BigDecimal price = new BigDecimal(unitPrice);
        BigDecimal marketValue = qty.multiply(price).setScale(2, RoundingMode.HALF_UP);
        return PortfolioHolding.builder()
                .holdingId(id)
                .symbol(symbol)
                .name(name)
                .assetClass(assetClass)
                .marketCap(marketCap)
                .owner(owner)
                .purchaseDate(purchaseDate)
                .quantity(qty)
                .unitPrice(price)
                .marketValue(marketValue)
                .costBasis(new BigDecimal(costBasis))
                .annualReturnPct(new BigDecimal(annualReturnPct))
                .build();
    }
}
