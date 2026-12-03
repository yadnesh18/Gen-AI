package com.portfolio.qainference.config;

import com.portfolio.qainference.model.HoldingDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.model.WealthUser;
import com.portfolio.qainference.repository.HoldingRepository;
import com.portfolio.qainference.repository.MutualFundRepository;
import com.portfolio.qainference.repository.PortfolioSnapshotRepository;
import com.portfolio.qainference.repository.TransactionRepository;
import com.portfolio.qainference.repository.WealthUserRepository;
import com.portfolio.qainference.service.MutualFundService;
import com.portfolio.qainference.service.PortfolioService;
import com.portfolio.qainference.service.TransactionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Seeds MongoDB wealth collections on startup only when collections are empty,
 * preserving user-added or updated records across restarts.
 */
@Slf4j
@Component
@ConditionalOnBean(MongoTemplate.class)
@RequiredArgsConstructor
public class WealthDataSeeder implements CommandLineRunner {

    private final WealthUserRepository userRepository;
    private final HoldingRepository holdingRepository;
    private final MutualFundRepository mutualFundRepository;
    private final TransactionRepository transactionRepository;
    private final PortfolioSnapshotRepository snapshotRepository;

    @Override
    public void run(String... args) {
        try {
            if (userRepository.count() == 0) {
                userRepository.saveAll(List.of(
                        WealthUser.builder().username("alice").displayName("Alice").role("ROLE_USER").accessibleOwners(List.of("Alice")).build(),
                        WealthUser.builder().username("bob").displayName("Bob").role("ROLE_USER").accessibleOwners(List.of("Bob")).build(),
                        WealthUser.builder().username("john.doe").displayName("John Doe").role("ROLE_USER").accessibleOwners(List.of("John Doe")).build(),
                        WealthUser.builder().username("sarah").displayName("Sarah").role("ROLE_USER").accessibleOwners(List.of("Sarah")).build(),
                        WealthUser.builder().username("advisor").displayName("Wealth Advisor").role("ROLE_ADVISOR").accessibleOwners(List.of("Alice", "Bob", "John Doe", "Sarah")).build()
                ));
                log.info("Seeded MongoDB 'users' collection.");
            }

            if (holdingRepository.count() == 0) {
                List<HoldingDocument> docs = PortfolioService.SEED_HOLDINGS.stream()
                        .map(h -> HoldingDocument.builder()
                                .holdingId(h.getHoldingId())
                                .symbol(h.getSymbol())
                                .name(h.getName())
                                .assetClass(h.getAssetClass())
                                .marketCap(h.getMarketCap())
                                .owner(h.getOwner())
                                .purchaseDate(h.getPurchaseDate())
                                .quantity(h.getQuantity())
                                .unitPrice(h.getUnitPrice())
                                .marketValue(h.getMarketValue())
                                .costBasis(h.getCostBasis())
                                .annualReturnPct(h.getAnnualReturnPct())
                                .build())
                        .toList();
                holdingRepository.saveAll(docs);
                log.info("Seeded MongoDB 'holdings' collection with {} records.", docs.size());
            }

            if (mutualFundRepository.count() == 0) {
                mutualFundRepository.saveAll(MutualFundService.SEED_MUTUAL_FUNDS);
                log.info("Seeded MongoDB 'mutual_funds' collection.");
            }

            if (transactionRepository.count() == 0) {
                transactionRepository.saveAll(TransactionService.SEED_TRANSACTIONS);
                log.info("Seeded MongoDB 'transactions' collection.");
            }

            if (snapshotRepository.count() == 0) {
                snapshotRepository.saveAll(List.of(
                        PortfolioSnapshotDocument.builder().owner("Alice").year(2025).asOfDate(LocalDate.of(2025, 12, 31))
                                .totalValue(new BigDecimal("142500.00")).costBasis(new BigDecimal("118000.00")).annualReturnPct(new BigDecimal("20.76")).build(),
                        PortfolioSnapshotDocument.builder().owner("Alice").year(2024).asOfDate(LocalDate.of(2024, 12, 31))
                                .totalValue(new BigDecimal("119200.00")).costBasis(new BigDecimal("104000.00")).annualReturnPct(new BigDecimal("14.62")).build(),
                        PortfolioSnapshotDocument.builder().owner("Bob").year(2025).asOfDate(LocalDate.of(2025, 12, 31))
                                .totalValue(new BigDecimal("62000.00")).costBasis(new BigDecimal("55000.00")).annualReturnPct(new BigDecimal("12.73")).build()
                ));
                log.info("Seeded MongoDB 'portfolio_snapshots' collection.");
            }
        } catch (Exception ex) {
            log.warn("MongoDB seeding skipped because MongoDB is currently unreachable: {}", ex.getMessage());
        }
    }
}
