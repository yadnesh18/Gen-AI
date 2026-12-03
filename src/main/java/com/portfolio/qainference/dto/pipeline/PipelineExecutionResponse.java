package com.portfolio.qainference.dto.pipeline;

import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.model.TransactionDocument;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Unified response returning every stage of the portfolio NL pipeline (Figures 7.1 - 7.6),
 * Phase 2 engine assessments (Confidence, Rule, Planner, Permission), domain records,
 * and an optional AI-generated summary.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Complete end-to-end NL query pipeline output")
public class PipelineExecutionResponse {

    private NormalizationResult normalization;
    private IntentClassificationResult intentClassification;
    private ExtractedEntities entityExtraction;
    private ExtractedFilters filterExtraction;
    private PortfolioExecutionRequest structuredRequest;
    private PortfolioExecutionResult executionResult;

    private ConfidenceAssessment confidenceAssessment;
    private RuleEvaluationResult ruleEvaluation;
    private ExecutionPlan executionPlan;
    private PermissionValidationResult permissionCheck;
    private LlmDisambiguationResponse llmDisambiguation;

    private List<MutualFundDocument> mutualFunds;
    private List<TransactionDocument> transactions;
    private List<PortfolioSnapshotDocument> historicalSnapshots;

    @Schema(description = "Optional natural-language answer synthesized by the LLM inference service")
    private String aiSummary;
}
