package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment;
import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment.ConfidenceBand;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult.RoutingDecision;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic rule engine governing query routing, intelligent fallback,
 * and multi-step planning triggers.
 */
@Service
public class RuleEngine {

    private static final List<String> MULTI_STEP_CUES = List.of(
            "compare", "last year", "previous year", "report", "insights", "and generate", "both"
    );

    /**
     * Evaluates deterministic routing and planning rules for a query.
     */
    public RuleEvaluationResult evaluate(String normalizedQuery,
                                         IntentClassificationResult intentResult,
                                         ConfidenceAssessment confidence) {
        List<String> triggered = new ArrayList<>();
        String query = normalizedQuery == null ? "" : normalizedQuery.toLowerCase(Locale.ROOT);
        boolean multiStep = MULTI_STEP_CUES.stream().anyMatch(query::contains);
        if (multiStep) {
            triggered.add("RULE_MULTI_STEP_OPERATION_DETECTED");
        }

        if (intentResult.getIntent() == PortfolioIntent.UNKNOWN || confidence.getBand() == ConfidenceBand.LOW) {
            triggered.add("RULE_INTELLIGENT_FALLBACK_ON_UNKNOWN_OR_LOW_CONFIDENCE");
            return RuleEvaluationResult.builder()
                    .decision(RoutingDecision.LLM_ASSISTED_FALLBACK)
                    .multiStepRequired(multiStep)
                    .triggeredRules(triggered)
                    .fallbackMessage("Unsupported or low-confidence query routed to intelligent fallback without failing execution.")
                    .build();
        }

        if (confidence.isAmbiguous() || confidence.getBand() == ConfidenceBand.MEDIUM) {
            triggered.add("RULE_CLARIFICATION_OR_LLM_DISAMBIGUATION");
            return RuleEvaluationResult.builder()
                    .decision(RoutingDecision.CLARIFICATION_REQUIRED)
                    .multiStepRequired(multiStep)
                    .triggeredRules(triggered)
                    .fallbackMessage("Ambiguous intent signals detected; clarification or LLM disambiguation recommended.")
                    .build();
        }

        triggered.add("RULE_HIGH_CONFIDENCE_DETERMINISTIC_EXECUTION");
        return RuleEvaluationResult.builder()
                .decision(RoutingDecision.DETERMINISTIC_EXECUTION)
                .multiStepRequired(multiStep)
                .triggeredRules(triggered)
                .build();
    }
}
