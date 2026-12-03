package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ExecutionPlan;
import com.portfolio.qainference.dto.pipeline.ExecutionPlan.PlanStep;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.RuleEvaluationResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Generates an ordered execution plan mapping classified intents and multi-step rules
 * to concrete backend wealth services.
 */
@Service
public class ExecutionPlanner {

    /**
     * Builds a single-step or multi-step execution plan for the given structured request.
     */
    public ExecutionPlan createPlan(PortfolioExecutionRequest request, RuleEvaluationResult ruleResult) {
        List<PlanStep> steps = new ArrayList<>();
        Map<String, Object> baseParams = new LinkedHashMap<>();
        if (request.getEntities() != null && !request.getEntities().isEmpty()) {
            baseParams.put("entities", request.getEntities());
        }
        if (request.getFilters() != null && !request.getFilters().isEmpty()) {
            baseParams.put("filters", request.getFilters());
        }

        PortfolioIntent intent = request.getIntent();
        if (intent == PortfolioIntent.MUTUAL_FUND_DETAILS) {
            steps.add(step(1, "MutualFundService", "getMutualFunds", baseParams));
        } else if (intent == PortfolioIntent.TRANSACTION_HISTORY) {
            steps.add(step(1, "TransactionService", "getTransactions", baseParams));
        } else if (intent == PortfolioIntent.PORTFOLIO_SUMMARY) {
            steps.add(step(1, "PortfolioService", "executePortfolioSummary", baseParams));
            steps.add(step(2, "MutualFundService", "getMutualFunds", baseParams));
            steps.add(step(3, "TransactionService", "getRecentTransactions", baseParams));
        } else {
            steps.add(step(1, "PortfolioService", "execute", baseParams));
            if (ruleResult != null && ruleResult.isMultiStepRequired()) {
                steps.add(step(2, "PortfolioService", "getHistoricalSnapshots", baseParams));
            }
        }

        String mode = steps.size() > 1 ? "MULTI_STEP" : "SINGLE_STEP";
        return ExecutionPlan.builder()
                .planId("plan-" + UUID.randomUUID().toString().substring(0, 8))
                .executionMode(mode)
                .steps(steps)
                .build();
    }

    private PlanStep step(int number, String serviceName, String operation, Map<String, Object> parameters) {
        return PlanStep.builder()
                .stepNumber(number)
                .serviceName(serviceName)
                .operation(operation)
                .parameters(parameters)
                .status("PLANNED")
                .build();
    }
}
