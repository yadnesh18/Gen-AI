package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment;
import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment.ConfidenceBand;
import com.portfolio.qainference.dto.pipeline.ExecutionPlan;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.PermissionValidationResult;
import com.portfolio.qainference.dto.pipeline.PipelineExecutionResponse;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult.RoutingDecision;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase2IntentEngineTest {

    private ConfidenceEngine confidenceEngine;
    private RuleEngine ruleEngine;
    private ExecutionPlanner executionPlanner;
    private PermissionValidator permissionValidator;
    private MutualFundService mutualFundService;
    private TransactionService transactionService;
    private PortfolioPipelineService pipelineService;

    @BeforeEach
    void setUp() {
        confidenceEngine = new ConfidenceEngine();
        ruleEngine = new RuleEngine();
        executionPlanner = new ExecutionPlanner();
        permissionValidator = new PermissionValidator(new EmptyProvider<>(), new EmptyProvider<>());
        mutualFundService = new MutualFundService(new EmptyProvider<>());
        transactionService = new TransactionService(new EmptyProvider<>());

        pipelineService = new PortfolioPipelineService(
                new TextNormalizationService(),
                new IntentClassificationService(),
                new EntityExtractionService(),
                new FilterExtractionService(),
                new StructuredRequestBuilderService(),
                new PortfolioService(),
                prompt -> "Stub AI summary",
                confidenceEngine,
                ruleEngine,
                executionPlanner,
                permissionValidator,
                mutualFundService,
                transactionService
        );
    }

    @Test
    void newWealthIntents_classifyAndExecuteCleanly() {
        PipelineExecutionResponse mfRes = pipelineService.runPipeline(
                "Show mutual fund details owned by Alice", false, "alice", "ROLE_USER");
        assertThat(mfRes.getIntentClassification().getIntent()).isEqualTo(PortfolioIntent.MUTUAL_FUND_DETAILS);
        assertThat(mfRes.getMutualFunds()).isNotEmpty();
        assertThat(mfRes.getMutualFunds()).allMatch(f -> "Alice".equalsIgnoreCase(f.getOwner()));
        assertThat(mfRes.getExecutionPlan().getSteps().get(0).getServiceName()).isEqualTo("MutualFundService");

        PipelineExecutionResponse txnRes = pipelineService.runPipeline(
                "Show transaction history for Alice", false, "alice", "ROLE_USER");
        assertThat(txnRes.getIntentClassification().getIntent()).isEqualTo(PortfolioIntent.TRANSACTION_HISTORY);
        assertThat(txnRes.getTransactions()).isNotEmpty();
        assertThat(txnRes.getExecutionPlan().getSteps().get(0).getServiceName()).isEqualTo("TransactionService");

        PipelineExecutionResponse summaryRes = pipelineService.runPipeline(
                "Give me an overall portfolio summary for Alice", false, "alice", "ROLE_USER");
        assertThat(summaryRes.getIntentClassification().getIntent()).isEqualTo(PortfolioIntent.PORTFOLIO_SUMMARY);
        assertThat(summaryRes.getExecutionPlan().getExecutionMode()).isEqualTo("MULTI_STEP");
        assertThat(summaryRes.getExecutionPlan().getSteps()).hasSize(3);
    }

    @Test
    void unsupportedQuery_triggersIntelligentFallbackWithoutBreakingFlow() {
        PipelineExecutionResponse res = pipelineService.runPipeline(
                "What is the weather in Mumbai today?", false);

        assertThat(res.getIntentClassification().getIntent()).isEqualTo(PortfolioIntent.UNKNOWN);
        assertThat(res.getConfidenceAssessment().getBand()).isEqualTo(ConfidenceBand.LOW);
        assertThat(res.getRuleEvaluation().getDecision()).isEqualTo(RoutingDecision.LLM_ASSISTED_FALLBACK);
        assertThat(res.getAiSummary()).contains("intelligent fallback");
    }

    @Test
    void ruleEngine_flagsMultiStepWhenComparisonRequested() {
        IntentClassificationResult intent = IntentClassificationResult.builder()
                .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                .confidence(0.92)
                .scoreMargin(1.5)
                .build();
        ConfidenceAssessment confidence = confidenceEngine.assess(intent);

        RuleEvaluationResult rule = ruleEngine.evaluate(
                "compare my portfolio value with last year", intent, confidence);

        assertThat(confidence.getBand()).isEqualTo(ConfidenceBand.HIGH);
        assertThat(rule.getDecision()).isEqualTo(RoutingDecision.DETERMINISTIC_EXECUTION);
        assertThat(rule.isMultiStepRequired()).isTrue();

        ExecutionPlan plan = executionPlanner.createPlan(
                PortfolioExecutionRequest.builder()
                        .requestId("req-multi")
                        .intent(PortfolioIntent.GET_PORTFOLIO_VALUE)
                        .entities(Map.of())
                        .filters(Map.of("owner", "Alice"))
                        .build(),
                rule);
        assertThat(plan.getExecutionMode()).isEqualTo("MULTI_STEP");
        assertThat(plan.getSteps()).hasSize(2);
    }

    @Test
    void permissionValidator_blocksCrossOwnerAccessAndAllowsAdvisor() {
        PermissionValidationResult selfAccess = permissionValidator.validate(
                "alice", "ROLE_USER", "Alice", PortfolioIntent.GET_PORTFOLIO_VALUE);
        assertThat(selfAccess.isAllowed()).isTrue();

        PermissionValidationResult advisorAccess = permissionValidator.validate(
                "advisor", "ROLE_ADVISOR", "Alice", PortfolioIntent.GET_PORTFOLIO_VALUE);
        assertThat(advisorAccess.isAllowed()).isTrue();

        assertThatThrownBy(() -> permissionValidator.validate(
                "bob", "ROLE_USER", "Alice", PortfolioIntent.GET_PORTFOLIO_VALUE))
                .isInstanceOf(UnauthorizedAccessException.class)
                .hasMessageContaining("not authorized");
    }

    private static final class EmptyProvider<T> implements ObjectProvider<T> {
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
