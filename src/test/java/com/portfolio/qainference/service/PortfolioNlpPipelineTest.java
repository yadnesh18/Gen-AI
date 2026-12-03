package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.NormalizationResult;
import com.portfolio.qainference.dto.pipeline.PipelineExecutionResponse;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.VariationsEvaluationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PortfolioNlpPipelineTest {

    private TextNormalizationService normalizationService;
    private IntentClassificationService intentService;
    private EntityExtractionService entityService;
    private FilterExtractionService filterService;
    private StructuredRequestBuilderService requestBuilderService;
    private PortfolioService portfolioService;
    private PortfolioPipelineService pipelineService;

    @BeforeEach
    void setUp() {
        normalizationService = new TextNormalizationService();
        intentService = new IntentClassificationService();
        entityService = new EntityExtractionService();
        filterService = new FilterExtractionService();
        requestBuilderService = new StructuredRequestBuilderService();
        portfolioService = new PortfolioService();
        AIChatService stubAiChat = prompt -> "Stub AI summary for: " + prompt;
        pipelineService = new PortfolioPipelineService(
                normalizationService,
                intentService,
                entityService,
                filterService,
                requestBuilderService,
                portfolioService,
                stubAiChat
        );
    }

    @Test
    void normalize_cleansWhitespaceContractionsHyphensAndPreservesIsoDates() {
        String raw = "  What's   the TOTAL   portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?! ";

        NormalizationResult result = normalizationService.normalize(raw);

        assertThat(result.getOriginalQuery()).isEqualTo(raw);
        assertThat(result.getNormalizedQuery())
                .isEqualTo("what is the total portfolio value for large cap equity bought after 2024-01-01 owned by alice");
        assertThat(result.getAppliedSteps()).isNotEmpty();
    }

    @Test
    void classify_mapsNaturalLanguageQueryToGetPortfolioValue() {
        NormalizationResult norm = normalizationService.normalize(
                "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?");

        IntentClassificationResult intent = intentService.classify(norm.getNormalizedQuery());

        assertThat(intent.getIntent()).isEqualTo(PortfolioIntent.GET_PORTFOLIO_VALUE);
        assertThat(intent.getConfidence()).isGreaterThanOrEqualTo(0.85);
        assertThat(intent.getMatchedKeywords()).contains("total portfolio value");
    }

    @Test
    void extractEntities_extractsAssetClassAndMarketCap() {
        NormalizationResult norm = normalizationService.normalize(
                "What is the total portfolio value for Large-Cap Equities?");

        ExtractedEntities entities = entityService.extract(norm.getNormalizedQuery());

        assertThat(entities.getAssetClass()).isEqualTo("Equity");
        assertThat(entities.getMarketCap()).isEqualTo("Large Cap");
        assertThat(entities.getEntities()).hasSize(2);
    }

    @Test
    void extractFilters_extractsPurchaseDateAndOwner() {
        String raw = "Show portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice";
        NormalizationResult norm = normalizationService.normalize(raw);

        ExtractedFilters filters = filterService.extract(raw, norm.getNormalizedQuery());

        assertThat(filters.getOwner()).isEqualTo("Alice");
        assertThat(filters.getPurchaseDate()).isNotNull();
        assertThat(filters.getPurchaseDate().getOperator()).isEqualTo("AFTER");
        assertThat(filters.getPurchaseDate().getFromDate()).isEqualTo("2024-01-01");
        assertThat(filters.getFilters()).hasSize(2);
    }

    @Test
    void extractFilters_supportsBetweenDatesAndPossessiveOwner() {
        String raw = "What is John Doe's portfolio return between 2024-01-01 and 2024-12-31?";
        NormalizationResult norm = normalizationService.normalize(raw);

        ExtractedFilters filters = filterService.extract(raw, norm.getNormalizedQuery());

        assertThat(filters.getOwner()).isEqualTo("John Doe");
        assertThat(filters.getPurchaseDate()).isNotNull();
        assertThat(filters.getPurchaseDate().getOperator()).isEqualTo("BETWEEN");
        assertThat(filters.getPurchaseDate().getFromDate()).isEqualTo("2024-01-01");
        assertThat(filters.getPurchaseDate().getToDate()).isEqualTo("2024-12-31");
    }

    @Test
    void runPipeline_buildsStructuredRequestAndExecutesPortfolioService() {
        String raw = "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?";

        PipelineExecutionResponse response = pipelineService.runPipeline(raw, false);

        PortfolioExecutionRequest structured = response.getStructuredRequest();
        assertThat(structured.getIntent()).isEqualTo(PortfolioIntent.GET_PORTFOLIO_VALUE);
        assertThat(structured.getEntities())
                .containsEntry("assetClass", "Equity")
                .containsEntry("marketCap", "Large Cap");
        assertThat(structured.getFilters()).containsEntry("owner", "Alice");

        PortfolioExecutionResult execution = response.getExecutionResult();
        assertThat(execution.getStatus()).isEqualTo("SUCCESS");
        assertThat(execution.getMatchedHoldingsCount()).isEqualTo(2);
        // AAPL (150 * 215.50 = 32325.00) + MSFT (125 * 440.00 = 55000.00) = 87325.00
        assertThat(execution.getTotalValue()).isEqualByComparingTo(new BigDecimal("87325.00"));
        assertThat(execution.getHoldings()).extracting("symbol").containsExactlyInAnyOrder("AAPL", "MSFT");
    }

    @ParameterizedTest
    @MethodSource("tenVariations")
    void tenNaturalLanguageVariations_mapToExpectedIntents(PortfolioPipelineService.VariationCase variation) {
        NormalizationResult norm = normalizationService.normalize(variation.query());
        IntentClassificationResult result = intentService.classify(norm.getNormalizedQuery());

        assertThat(result.getIntent())
                .as("Query %d: %s", variation.id(), variation.query())
                .isEqualTo(variation.expectedIntent());
    }

    @Test
    void evaluateTenVariations_reportsFullAccuracy() {
        VariationsEvaluationResponse report = pipelineService.evaluateTenVariations();

        assertThat(report.getTotalQueries()).isEqualTo(10);
        assertThat(report.getMatchedCount()).isEqualTo(10);
        assertThat(report.getAccuracyPercentage()).isEqualTo(100.0);
    }

    static Stream<PortfolioPipelineService.VariationCase> tenVariations() {
        return PortfolioPipelineService.TEN_VARIATIONS.stream();
    }
}
