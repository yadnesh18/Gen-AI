package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Execution plan produced by the Execution Planner detailing one or more backend operations.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Structured multi-step execution plan")
public class ExecutionPlan {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PlanStep {
        private int stepNumber;
        private String serviceName;
        private String operation;
        private Map<String, Object> parameters;
        private String status;
    }

    private String planId;
    private String executionMode;
    private List<PlanStep> steps;
}
