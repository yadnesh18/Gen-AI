package com.portfolio.qainference.service;

import com.portfolio.qainference.config.AiProperties;
import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment;
import com.portfolio.qainference.dto.pipeline.ExecutionPlan;
import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.LlmDisambiguationResponse;
import com.portfolio.qainference.dto.pipeline.NormalizationResult;
import com.portfolio.qainference.dto.pipeline.PermissionValidationResult;
import com.portfolio.qainference.dto.pipeline.PipelineExecutionResponse;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.QueryVariationResult;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult.RoutingDecision;
import com.portfolio.qainference.dto.pipeline.VariationsEvaluationResponse;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.model.TransactionDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrates the full Intent Engine pipeline: normalization, intent classification,
 * entity/filter extraction, confidence assessment, rule engine, execution planner,
 * permission validation, intelligent LLM fallback, deterministic wealth business services,
 * and 10-variation evaluation.
 */
@Slf4j
@Service
public class PortfolioPipelineService {

    private static final String SUMMARY_SYSTEM_PROMPT =
            "You are a factual Wealth Management assistant. Summarize ONLY the verified backend metrics provided in Context. Never invent or alter numbers, and never recommend specific stocks to buy.";

    public record VariationCase(int id, String query, PortfolioIntent expectedIntent) {
    }

    public static final List<VariationCase> TEN_VARIATIONS = List.of(
            new VariationCase(1,
                    "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?",
                    PortfolioIntent.GET_PORTFOLIO_VALUE),
            new VariationCase(2,
                    "How much is John Doe's Large-Cap stock portfolio worth right now?",
                    PortfolioIntent.GET_PORTFOLIO_VALUE),
            new VariationCase(3,
                    "Calculate the current market value and AUM of all Fixed Income bonds.",
                    PortfolioIntent.GET_PORTFOLIO_VALUE),
            new VariationCase(4,
                    "Show holdings for Mid-Cap Equities owned by Alice purchased after 2024-01-01.",
                    PortfolioIntent.GET_PORTFOLIO_HOLDINGS),
            new VariationCase(5,
                    "List holdings and positions in Small-Cap stocks held by Bob.",
                    PortfolioIntent.GET_PORTFOLIO_HOLDINGS),
            new VariationCase(6,
                    "What is the annual return and CAGR performance for Alice's Large-Cap Equities?",
                    PortfolioIntent.GET_PORTFOLIO_PERFORMANCE),
            new VariationCase(7,
                    "How did John Doe's portfolio perform in terms of unrealized gain and ROI?",
                    PortfolioIntent.GET_PORTFOLIO_PERFORMANCE),
            new VariationCase(8,
                    "Give me the asset allocation breakdown across equities and bonds for Alice.",
                    PortfolioIntent.GET_ASSET_ALLOCATION),
            new VariationCase(9,
                    "Show the portfolio distribution and weights by asset class for Bob.",
                    PortfolioIntent.GET_ASSET_ALLOCATION),
            new VariationCase(10,
                    "Assess the volatility, beta, and portfolio risk for Small-Cap Equities.",
                    PortfolioIntent.GET_PORTFOLIO_RISK)
    );

    private final TextNormalizationService normalizationService;
    private final IntentClassificationService intentClassificationService;
    private final EntityExtractionService entityExtractionService;
    private final FilterExtractionService filterExtractionService;
    private final StructuredRequestBuilderService requestBuilderService;
    private final PortfolioService portfolioService;
    private final AIChatService aiChatService;
    private final ConfidenceEngine confidenceEngine;
    private final RuleEngine ruleEngine;
    private final ExecutionPlanner executionPlanner;
    private final PermissionValidator permissionValidator;
    private final MutualFundService mutualFundService;
    private final TransactionService transactionService;
    private final LlmService llmService;
    private final AiProperties aiProperties;

    public PortfolioPipelineService(TextNormalizationService normalizationService,
                                    IntentClassificationService intentClassificationService,
                                    EntityExtractionService entityExtractionService,
                                    FilterExtractionService filterExtractionService,
                                    StructuredRequestBuilderService requestBuilderService,
                                    PortfolioService portfolioService,
                                    AIChatService aiChatService) {
        this(normalizationService, intentClassificationService, entityExtractionService,
                filterExtractionService, requestBuilderService, portfolioService, aiChatService,
                new ConfidenceEngine(), new RuleEngine(), new ExecutionPlanner(),
                null, new MutualFundService(new EmptyProvider<>()), new TransactionService(new EmptyProvider<>()),
                null, new AiProperties());
    }

    public PortfolioPipelineService(TextNormalizationService normalizationService,
                                    IntentClassificationService intentClassificationService,
                                    EntityExtractionService entityExtractionService,
                                    FilterExtractionService filterExtractionService,
                                    StructuredRequestBuilderService requestBuilderService,
                                    PortfolioService portfolioService,
                                    AIChatService aiChatService,
                                    ConfidenceEngine confidenceEngine,
                                    RuleEngine ruleEngine,
                                    ExecutionPlanner executionPlanner,
                                    PermissionValidator permissionValidator,
                                    MutualFundService mutualFundService,
                                    TransactionService transactionService) {
        this(normalizationService, intentClassificationService, entityExtractionService,
                filterExtractionService, requestBuilderService, portfolioService, aiChatService,
                confidenceEngine, ruleEngine, executionPlanner, permissionValidator,
                mutualFundService, transactionService, null, new AiProperties());
    }

    @Autowired
    public PortfolioPipelineService(TextNormalizationService normalizationService,
                                    IntentClassificationService intentClassificationService,
                                    EntityExtractionService entityExtractionService,
                                    FilterExtractionService filterExtractionService,
                                    StructuredRequestBuilderService requestBuilderService,
                                    PortfolioService portfolioService,
                                    AIChatService aiChatService,
                                    ConfidenceEngine confidenceEngine,
                                    RuleEngine ruleEngine,
                                    ExecutionPlanner executionPlanner,
                                    PermissionValidator permissionValidator,
                                    MutualFundService mutualFundService,
                                    TransactionService transactionService,
                                    @Autowired(required = false) LlmService llmService,
                                    @Autowired(required = false) AiProperties aiProperties) {
        this.normalizationService = normalizationService;
        this.intentClassificationService = intentClassificationService;
        this.entityExtractionService = entityExtractionService;
        this.filterExtractionService = filterExtractionService;
        this.requestBuilderService = requestBuilderService;
        this.portfolioService = portfolioService;
        this.aiChatService = aiChatService;
        this.confidenceEngine = confidenceEngine;
        this.ruleEngine = ruleEngine;
        this.executionPlanner = executionPlanner;
        this.permissionValidator = permissionValidator;
        this.mutualFundService = mutualFundService;
        this.transactionService = transactionService;
        this.llmService = llmService;
        this.aiProperties = aiProperties != null ? aiProperties : new AiProperties();
    }

    /**
     * Backward-compatible pipeline invocation with default system actor context.
     */
    public PipelineExecutionResponse runPipeline(String query, boolean includeAiSummary) {
        return runPipeline(query, includeAiSummary, null, null);
    }

    /**
     * Runs the full Intent Engine pipeline with intelligent LLM fallback for low-confidence queries
     * and explicit actor permission validation.
     */
    public PipelineExecutionResponse runPipeline(String query,
                                                 boolean includeAiSummary,
                                                 String actorUsername,
                                                 String actorRole) {
        NormalizationResult normalization = normalizationService.normalize(query);
        IntentClassificationResult intentResult = intentClassificationService.classify(normalization.getNormalizedQuery());
        ExtractedEntities entities = entityExtractionService.extract(normalization.getNormalizedQuery());
        ExtractedFilters filters = filterExtractionService.extract(query, normalization.getNormalizedQuery());

        ConfidenceAssessment confidence = confidenceEngine.assess(intentResult);
        RuleEvaluationResult ruleResult = ruleEngine.evaluate(normalization.getNormalizedQuery(), intentResult, confidence);
        LlmDisambiguationResponse disambiguation = null;

        // Avoid unnecessary LLM calls for high-confidence deterministic queries; invoke only on fallback/clarification.
        if (ruleResult.getDecision() != RoutingDecision.DETERMINISTIC_EXECUTION
                && llmService != null
                && aiProperties.isEnableLlmFallback()) {
            disambiguation = attemptLlmDisambiguation(query, intentResult, confidence);
            if (disambiguation != null
                    && !disambiguation.isClarificationNeeded()
                    && disambiguation.getResolvedIntent() != null
                    && disambiguation.getResolvedIntent() != PortfolioIntent.UNKNOWN) {
                intentResult.setIntent(disambiguation.getResolvedIntent());
                intentResult.setRationale("Disambiguated by LLM fallback: " + disambiguation.getExplanation());
            }
        }

        PortfolioExecutionRequest structuredRequest = requestBuilderService.buildRequest(intentResult, entities, filters);
        ExecutionPlan plan = executionPlanner.createPlan(structuredRequest, ruleResult);

        PermissionValidationResult permissionCheck = permissionValidator != null
                ? permissionValidator.validate(actorUsername, actorRole, filters.getOwner(), intentResult.getIntent())
                : PermissionValidationResult.builder().actor("system-default").role("ROLE_ADVISOR").allowed(true).build();

        PortfolioExecutionResult executionResult = portfolioService.execute(structuredRequest);
        List<MutualFundDocument> mutualFunds = null;
        List<TransactionDocument> transactions = null;
        List<PortfolioSnapshotDocument> snapshots = null;

        PortfolioIntent intent = intentResult.getIntent();
        if (intent == PortfolioIntent.MUTUAL_FUND_DETAILS || intent == PortfolioIntent.PORTFOLIO_SUMMARY) {
            mutualFunds = mutualFundService.findMutualFunds(filters.getOwner(), entities.getAssetClass());
        }
        if (intent == PortfolioIntent.TRANSACTION_HISTORY || intent == PortfolioIntent.PORTFOLIO_SUMMARY) {
            transactions = transactionService.findTransactions(filters.getOwner());
        }
        if (ruleResult.isMultiStepRequired()) {
            snapshots = portfolioService.getHistoricalSnapshots(filters.getOwner());
        }

        markPlanCompleted(plan);

        String aiSummary = resolveSummaryText(query, includeAiSummary, executionResult, ruleResult, disambiguation);

        return PipelineExecutionResponse.builder()
                .normalization(normalization)
                .intentClassification(intentResult)
                .entityExtraction(entities)
                .filterExtraction(filters)
                .structuredRequest(structuredRequest)
                .executionResult(executionResult)
                .confidenceAssessment(confidence)
                .ruleEvaluation(ruleResult)
                .executionPlan(plan)
                .permissionCheck(permissionCheck)
                .llmDisambiguation(disambiguation)
                .mutualFunds(mutualFunds)
                .transactions(transactions)
                .historicalSnapshots(snapshots)
                .aiSummary(aiSummary)
                .build();
    }

    /**
     * Evaluates all ten natural-language variations (Figure 7.7) through the pipeline.
     */
    public VariationsEvaluationResponse evaluateTenVariations() {
        List<QueryVariationResult> results = new ArrayList<>(TEN_VARIATIONS.size());
        int matched = 0;

        for (VariationCase variation : TEN_VARIATIONS) {
            NormalizationResult norm = normalizationService.normalize(variation.query());
            IntentClassificationResult intent = intentClassificationService.classify(norm.getNormalizedQuery());
            ExtractedEntities entities = entityExtractionService.extract(norm.getNormalizedQuery());
            ExtractedFilters filters = filterExtractionService.extract(variation.query(), norm.getNormalizedQuery());

            boolean isMatch = intent.getIntent() == variation.expectedIntent();
            if (isMatch) {
                matched++;
            }

            results.add(QueryVariationResult.builder()
                    .id(variation.id())
                    .originalQuery(variation.query())
                    .normalizedQuery(norm.getNormalizedQuery())
                    .expectedIntent(variation.expectedIntent())
                    .predictedIntent(intent.getIntent())
                    .matched(isMatch)
                    .confidence(intent.getConfidence())
                    .entities(entities)
                    .filters(filters)
                    .build());
        }

        double accuracy = Math.round((matched * 100.0 / TEN_VARIATIONS.size()) * 100.0) / 100.0;
        return VariationsEvaluationResponse.builder()
                .totalQueries(TEN_VARIATIONS.size())
                .matchedCount(matched)
                .accuracyPercentage(accuracy)
                .variations(results)
                .build();
    }

    private LlmDisambiguationResponse attemptLlmDisambiguation(String query,
                                                               IntentClassificationResult intentResult,
                                                               ConfidenceAssessment confidence) {
        try {
            return llmService.disambiguateQuery(query, intentResult.getIntent(), confidence.getReason());
        } catch (Exception ex) {
            log.warn("LLM fallback unavailable or failed; continuing with deterministic fallback: {}", ex.getMessage());
            return null;
        }
    }

    private String resolveSummaryText(String query,
                                      boolean includeAiSummary,
                                      PortfolioExecutionResult executionResult,
                                      RuleEvaluationResult ruleResult,
                                      LlmDisambiguationResponse disambiguation) {
        if (includeAiSummary) {
            String composedPrompt = buildAiPrompt(query, executionResult, ruleResult);
            return llmService != null
                    ? llmService.generateText(SUMMARY_SYSTEM_PROMPT, composedPrompt)
                    : aiChatService.generateAnswer(composedPrompt);
        }
        if (disambiguation != null && disambiguation.isClarificationNeeded()) {
            return disambiguation.getClarificationQuestion();
        }
        if (disambiguation != null && disambiguation.getExplanation() != null) {
            return disambiguation.getExplanation();
        }
        if (ruleResult.getDecision() == RoutingDecision.LLM_ASSISTED_FALLBACK) {
            return ruleResult.getFallbackMessage();
        }
        return null;
    }

    private void markPlanCompleted(ExecutionPlan plan) {
        if (plan != null && plan.getSteps() != null) {
            plan.getSteps().forEach(step -> step.setStatus("COMPLETED"));
        }
    }

    private String buildAiPrompt(String originalQuery,
                                 PortfolioExecutionResult result,
                                 RuleEvaluationResult ruleResult) {
        return "Context:\n"
                + "Intent: " + result.getIntent() + "\n"
                + "Routing Decision: " + ruleResult.getDecision() + "\n"
                + "Matched Holdings Count: " + result.getMatchedHoldingsCount() + "\n"
                + "Total Value: $" + result.getTotalValue() + " " + result.getCurrency() + "\n"
                + "Unrealized Gain: $" + result.getUnrealizedGain() + " (" + result.getReturnPct() + "%)\n"
                + "Summary: " + result.getSummary() + "\n\n"
                + "Question:\n" + originalQuery;
    }

    private static final class EmptyProvider<T> implements org.springframework.beans.factory.ObjectProvider<T> {
        @Override
        public T getObject(Object... args) {
            throw new UnsupportedOperationException();
        }

        @Override
        public T getIfAvailable() {
            return null;
        }

        @Override
        public T getIfUnique() {
            return null;
        }

        @Override
        public T getObject() {
            throw new UnsupportedOperationException();
        }
    }
}
