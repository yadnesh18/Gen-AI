package com.portfolio.qainference.service;

import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.repository.MutualFundRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Business service retrieving and filtering mutual fund holdings from MongoDB
 * with deterministic in-memory fallback.
 */
@Slf4j
@Service
public class MutualFundService {

    public static final List<MutualFundDocument> SEED_MUTUAL_FUNDS = List.of(
            MutualFundDocument.builder()
                    .fundCode("MF-LCG-01")
                    .fundName("Vanguard Blue Chip Growth Fund")
                    .category("Large Cap Equity")
                    .assetClass("Equity")
                    .riskRating("Moderate-High")
                    .owner("Alice")
                    .nav(new BigDecimal("142.80"))
                    .expenseRatioPct(new BigDecimal("0.18"))
                    .oneYearReturnPct(new BigDecimal("18.40"))
                    .threeYearCagrPct(new BigDecimal("13.25"))
                    .investedAmount(new BigDecimal("25000.00"))
                    .currentValue(new BigDecimal("29600.00"))
                    .purchaseDate(LocalDate.of(2024, 2, 14))
                    .build(),
            MutualFundDocument.builder()
                    .fundCode("MF-BAL-02")
                    .fundName("Fidelity Balanced Advantage Fund")
                    .category("Balanced Advantage")
                    .assetClass("Fixed Income")
                    .riskRating("Moderate")
                    .owner("Alice")
                    .nav(new BigDecimal("64.50"))
                    .expenseRatioPct(new BigDecimal("0.32"))
                    .oneYearReturnPct(new BigDecimal("11.20"))
                    .threeYearCagrPct(new BigDecimal("9.80"))
                    .investedAmount(new BigDecimal("20000.00"))
                    .currentValue(new BigDecimal("22240.00"))
                    .purchaseDate(LocalDate.of(2024, 5, 1))
                    .build(),
            MutualFundDocument.builder()
                    .fundCode("MF-MID-03")
                    .fundName("T. Rowe Price Mid-Cap Opportunities")
                    .category("Mid Cap Equity")
                    .assetClass("Equity")
                    .riskRating("High")
                    .owner("Bob")
                    .nav(new BigDecimal("89.10"))
                    .expenseRatioPct(new BigDecimal("0.45"))
                    .oneYearReturnPct(new BigDecimal("15.90"))
                    .threeYearCagrPct(new BigDecimal("12.10"))
                    .investedAmount(new BigDecimal("18000.00"))
                    .currentValue(new BigDecimal("20862.00"))
                    .purchaseDate(LocalDate.of(2024, 4, 20))
                    .build(),
            MutualFundDocument.builder()
                    .fundCode("MF-DEBT-04")
                    .fundName("PIMCO Short-Term Corporate Bond Fund")
                    .category("Debt / Corporate Bond")
                    .assetClass("Fixed Income")
                    .riskRating("Low")
                    .owner("John Doe")
                    .nav(new BigDecimal("28.40"))
                    .expenseRatioPct(new BigDecimal("0.25"))
                    .oneYearReturnPct(new BigDecimal("6.40"))
                    .threeYearCagrPct(new BigDecimal("5.15"))
                    .investedAmount(new BigDecimal("30000.00"))
                    .currentValue(new BigDecimal("31920.00"))
                    .purchaseDate(LocalDate.of(2023, 12, 10))
                    .build()
    );

    private final MutualFundRepository mutualFundRepository;

    public MutualFundService(ObjectProvider<MutualFundRepository> repositoryProvider) {
        this.mutualFundRepository = repositoryProvider.getIfAvailable();
    }

    /**
     * Returns mutual funds optionally filtered by owner and asset class.
     */
    public List<MutualFundDocument> findMutualFunds(String owner, String assetClass) {
        List<MutualFundDocument> source = loadAll();
        boolean filterAssetClass = assetClass != null
                && !assetClass.isBlank()
                && !"Mutual Fund".equalsIgnoreCase(assetClass);
        return source.stream()
                .filter(f -> owner == null || owner.isBlank() || f.getOwner().equalsIgnoreCase(owner))
                .filter(f -> !filterAssetClass || f.getAssetClass().equalsIgnoreCase(assetClass))
                .toList();
    }

    private List<MutualFundDocument> loadAll() {
        if (mutualFundRepository != null) {
            try {
                List<MutualFundDocument> dbFunds = mutualFundRepository.findAll();
                if (!dbFunds.isEmpty()) {
                    return dbFunds;
                }
            } catch (Exception ex) {
                log.debug("MongoDB mutual fund query failed; using seed fallback: {}", ex.getMessage());
            }
        }
        return SEED_MUTUAL_FUNDS;
    }
}
