package com.portfolio.qainference.service;

import com.portfolio.qainference.model.TransactionDocument;
import com.portfolio.qainference.repository.TransactionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Business service retrieving portfolio transaction history from MongoDB
 * with deterministic in-memory fallback.
 */
@Slf4j
@Service
public class TransactionService {

    public static final List<TransactionDocument> SEED_TRANSACTIONS = List.of(
            TransactionDocument.builder()
                    .transactionId("TXN-901")
                    .owner("Alice")
                    .symbol("MSFT")
                    .assetType("EQUITY")
                    .transactionType("BUY")
                    .quantity(new BigDecimal("125"))
                    .price(new BigDecimal("380.00"))
                    .amount(new BigDecimal("47500.00"))
                    .transactionDate(LocalDate.of(2024, 6, 10))
                    .notes("Large Cap tech allocation")
                    .build(),
            TransactionDocument.builder()
                    .transactionId("TXN-902")
                    .owner("Alice")
                    .symbol("AAPL")
                    .assetType("EQUITY")
                    .transactionType("BUY")
                    .quantity(new BigDecimal("150"))
                    .price(new BigDecimal("180.00"))
                    .amount(new BigDecimal("27000.00"))
                    .transactionDate(LocalDate.of(2024, 3, 15))
                    .notes("Core equity purchase")
                    .build(),
            TransactionDocument.builder()
                    .transactionId("TXN-903")
                    .owner("Alice")
                    .symbol("MF-LCG-01")
                    .assetType("MUTUAL_FUND")
                    .transactionType("SIP")
                    .quantity(new BigDecimal("175"))
                    .price(new BigDecimal("142.80"))
                    .amount(new BigDecimal("25000.00"))
                    .transactionDate(LocalDate.of(2024, 2, 14))
                    .notes("Quarterly mutual fund investment")
                    .build(),
            TransactionDocument.builder()
                    .transactionId("TXN-904")
                    .owner("Bob")
                    .symbol("VOO")
                    .assetType("ETF")
                    .transactionType("BUY")
                    .quantity(new BigDecimal("90"))
                    .price(new BigDecimal("450.00"))
                    .amount(new BigDecimal("40500.00"))
                    .transactionDate(LocalDate.of(2024, 5, 18))
                    .notes("S&P 500 ETF position")
                    .build(),
            TransactionDocument.builder()
                    .transactionId("TXN-905")
                    .owner("John Doe")
                    .symbol("GOOGL")
                    .assetType("EQUITY")
                    .transactionType("BUY")
                    .quantity(new BigDecimal("180"))
                    .price(new BigDecimal("147.22"))
                    .amount(new BigDecimal("26500.00"))
                    .transactionDate(LocalDate.of(2024, 1, 20))
                    .notes("Large Cap equity entry")
                    .build()
    );

    private final TransactionRepository transactionRepository;

    public TransactionService(ObjectProvider<TransactionRepository> repositoryProvider) {
        this.transactionRepository = repositoryProvider.getIfAvailable();
    }

    /**
     * Returns transaction records filtered optionally by owner.
     */
    public List<TransactionDocument> findTransactions(String owner) {
        List<TransactionDocument> source = loadAll();
        return source.stream()
                .filter(t -> owner == null || owner.isBlank() || t.getOwner().equalsIgnoreCase(owner))
                .sorted(Comparator.comparing(TransactionDocument::getTransactionDate).reversed())
                .toList();
    }

    private List<TransactionDocument> loadAll() {
        if (transactionRepository != null) {
            try {
                List<TransactionDocument> dbTxns = transactionRepository.findAllByOrderByTransactionDateDesc();
                if (!dbTxns.isEmpty()) {
                    return dbTxns;
                }
            } catch (Exception ex) {
                log.debug("MongoDB transaction query failed; using seed fallback: {}", ex.getMessage());
            }
        }
        return SEED_TRANSACTIONS;
    }
}
