package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Rule engine decision governing routing, fallback behavior, and multi-step planning.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Rule engine evaluation output")
public class RuleEvaluationResult {

    public enum RoutingDecision {
        DETERMINISTIC_EXECUTION,
        CLARIFICATION_REQUIRED,
        LLM_ASSISTED_FALLBACK
    }

    private RoutingDecision decision;
    private boolean multiStepRequired;
    private List<String> triggeredRules;
    private String fallbackMessage;
}
