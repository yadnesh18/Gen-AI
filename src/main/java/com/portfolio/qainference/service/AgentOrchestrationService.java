package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.agent.AgentQueryRequest;
import com.portfolio.qainference.dto.agent.AgentQueryResponse;
import com.portfolio.qainference.dto.agent.AgentToolPlan;
import com.portfolio.qainference.dto.agent.ProposedToolCall;
import com.portfolio.qainference.dto.agent.ToolExecutionTrace;
import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.NormalizationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Multi-step Agentic Orchestration Service:
 * 1. Sanitizes user request and extracts entities/filters.
 * 2. Plans multi-step tool calls (via LLM tool planner or deterministic fallback planner).
 * 3. Validates every tool call against {@link WealthToolRegistry} and {@link PermissionValidator}.
 * 4. Executes backend services deterministically and passes verified metrics to {@link LlmService} for explanation.
 */
@Slf4j
@Service
public class AgentOrchestrationService {

    private static final String PLANNER_SYSTEM_PROMPT = """
            You are an Agentic Wealth Execution Planner.
            Given a user query, select 1 to 4 tools ONLY from this whitelist:
            - getPortfolioValue
            - getPortfolioHoldings
            - getPortfolioPerformance
            - getAssetAllocation
            - getMutualFundDetails
            - compareMutualFunds
            - getTransactionHistory
            - compareHistoricalPerformance
            - generatePerformanceReport
            Respond strictly with valid JSON matching:
            {"goal":"...", "plannerSource":"LLM_PROPOSED", "toolCalls":[{"toolName":"...", "reason":"...", "parameters":{}}]}
            """;

    private static final String EXPLANATION_SYSTEM_PROMPT = """
            You are a factual Wealth Management analyst.
            Explain ONLY the verified backend metrics provided in JSON.
            Never invent financial numbers or recommend buying/selling specific securities.
            Clearly separate factual figures from high-level interpretation.
            """;

    private static final String NON_ADVISORY_DISCLAIMER =
            "Calculations are produced deterministically by backend wealth services. AI commentary is informational only and not personalized investment advice.";

    private final TextNormalizationService normalizationService;
    private final EntityExtractionService entityExtractionService;
    private final FilterExtractionService filterExtractionService;
    private final PermissionValidator permissionValidator;
    private final WealthToolRegistry toolRegistry;
    private final PromptSanitizer promptSanitizer;
    private final LlmService llmService;
    private final ObjectMapper objectMapper;
    private final ConversationalMemoryService memoryService;

    public AgentOrchestrationService(TextNormalizationService normalizationService,
                                     EntityExtractionService entityExtractionService,
                                     FilterExtractionService filterExtractionService,
                                     PermissionValidator permissionValidator,
                                     WealthToolRegistry toolRegistry,
                                     PromptSanitizer promptSanitizer,
                                     LlmService llmService,
                                     ObjectMapper objectMapper) {
        this(normalizationService, entityExtractionService, filterExtractionService,
                permissionValidator, toolRegistry, promptSanitizer, llmService, objectMapper, null);
    }

    @Autowired
    public AgentOrchestrationService(TextNormalizationService normalizationService,
                                     EntityExtractionService entityExtractionService,
                                     FilterExtractionService filterExtractionService,
                                     PermissionValidator permissionValidator,
                                     WealthToolRegistry toolRegistry,
                                     PromptSanitizer promptSanitizer,
                                     @Autowired(required = false) LlmService llmService,
                                     ObjectMapper objectMapper,
                                     @Autowired(required = false) ConversationalMemoryService memoryService) {
        this.normalizationService = normalizationService;
        this.entityExtractionService = entityExtractionService;
        this.filterExtractionService = filterExtractionService;
        this.permissionValidator = permissionValidator;
        this.toolRegistry = toolRegistry;
        this.promptSanitizer = promptSanitizer;
        this.llmService = llmService;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
        this.memoryService = memoryService;
    }

    /**
     * Orchestrates planning, permission validation, controlled tool execution, and AI explanation.
     */
    public AgentQueryResponse executeAgentQuery(AgentQueryRequest request,
                                                String actorUsername,
                                                String actorRole) {
        String safeQuery = promptSanitizer.sanitizeUserInput(request.getQuery());
        String effectiveSessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : null;

        String resolvedQuery = safeQuery;
        String inheritedOwner = null;
        if (memoryService != null && effectiveSessionId != null) {
            ConversationalMemoryService.ResolvedFollowUp followUp =
                    memoryService.resolveFollowUpQuery(effectiveSessionId, actorUsername, safeQuery);
            resolvedQuery = followUp.resolvedQuery();
            inheritedOwner = followUp.inheritedOwner();
        }

        NormalizationResult norm = normalizationService.normalize(resolvedQuery);
        ExtractedEntities entities = entityExtractionService.extract(norm.getNormalizedQuery());
        ExtractedFilters filters = filterExtractionService.extract(resolvedQuery, norm.getNormalizedQuery());

        String targetOwner = resolveTargetOwner(
                request.getOwner(),
                filters.getOwner() != null ? filters.getOwner() : inheritedOwner,
                actorUsername);

        // Validate actor authorization against the resolved owner before executing any backend tools.
        permissionValidator.validate(actorUsername, actorRole, targetOwner, PortfolioIntent.PORTFOLIO_SUMMARY);

        AgentToolPlan plan = createPlan(request, resolvedQuery, norm.getNormalizedQuery(), entities);
        List<ToolExecutionTrace> traces = new ArrayList<>();
        Map<String, Object> verifiedMetrics = new LinkedHashMap<>();

        List<ProposedToolCall> calls = plan.getToolCalls() != null ? plan.getToolCalls() : List.of();
        for (int i = 0; i < calls.size(); i++) {
            ProposedToolCall call = calls.get(i);
            String stepOwner = resolveStepOwner(call.getParameters(), targetOwner);
            // Validate every tool step's owner before execution so LLM parameters cannot escalate access.
            permissionValidator.validate(actorUsername, actorRole, stepOwner, PortfolioIntent.PORTFOLIO_SUMMARY);

            Map<String, Object> enrichedParams = enrichParameters(call.getParameters(), entities);
            ToolExecutionTrace trace = toolRegistry.executeTool(
                    i + 1, call.getToolName(), stepOwner, enrichedParams, verifiedMetrics);
            traces.add(trace);
        }

        String explanation = generateExplanation(request, resolvedQuery, verifiedMetrics, traces);

        if (memoryService != null && effectiveSessionId != null) {
            Map<String, String> entitySummary = new LinkedHashMap<>();
            if (entities.getAssetClass() != null) {
                entitySummary.put("assetClass", entities.getAssetClass());
            }
            if (entities.getMarketCap() != null) {
                entitySummary.put("marketCap", entities.getMarketCap());
            }
            memoryService.recordInteraction(
                    effectiveSessionId,
                    actorUsername,
                    safeQuery,
                    resolvedQuery,
                    inferIntentFromPlan(plan),
                    targetOwner,
                    entitySummary,
                    explanation);
        }

        return AgentQueryResponse.builder()
                .requestId("agt-" + UUID.randomUUID().toString().substring(0, 8))
                .sessionId(effectiveSessionId)
                .resolvedQuery(resolvedQuery)
                .status("SUCCESS")
                .actor(actorUsername != null && !actorUsername.isBlank() ? actorUsername : "system-default")
                .targetOwner(targetOwner)
                .plan(plan)
                .traces(traces)
                .verifiedMetrics(verifiedMetrics)
                .aiExplanation(explanation)
                .disclaimer(NON_ADVISORY_DISCLAIMER)
                .build();
    }

    private PortfolioIntent inferIntentFromPlan(AgentToolPlan plan) {
        if (plan == null || plan.getToolCalls() == null || plan.getToolCalls().isEmpty()) {
            return PortfolioIntent.PORTFOLIO_SUMMARY;
        }
        String firstTool = plan.getToolCalls().get(0).getToolName();
        return switch (firstTool) {
            case "getMutualFundDetails", "compareMutualFunds" -> PortfolioIntent.MUTUAL_FUND_DETAILS;
            case "getAssetAllocation" -> PortfolioIntent.GET_ASSET_ALLOCATION;
            case "getPortfolioPerformance" -> PortfolioIntent.GET_PORTFOLIO_PERFORMANCE;
            case "getTransactionHistory" -> PortfolioIntent.TRANSACTION_HISTORY;
            default -> PortfolioIntent.GET_PORTFOLIO_VALUE;
        };
    }

    private AgentToolPlan createPlan(AgentQueryRequest request,
                                     String resolvedQuery,
                                     String normalizedQuery,
                                     ExtractedEntities entities) {
        if (request.isUseLlmPlanner() && llmService != null) {
            try {
                AgentToolPlan llmPlan = llmService.generateJson(
                        PLANNER_SYSTEM_PROMPT,
                        "User Query: " + resolvedQuery + "\nExtracted Entities: " + entities,
                        AgentToolPlan.class);
                if (llmPlan != null && llmPlan.getToolCalls() != null && !llmPlan.getToolCalls().isEmpty()) {
                    llmPlan.setPlannerSource("LLM_PROPOSED");
                    return llmPlan;
                }
            } catch (Exception ex) {
                log.warn("LLM tool planner unavailable; falling back to deterministic multi-step planner: {}", ex.getMessage());
            }
        }
        return buildDeterministicPlan(normalizedQuery);
    }

    private AgentToolPlan buildDeterministicPlan(String normalizedQuery) {
        String q = normalizedQuery == null ? "" : normalizedQuery.toLowerCase(Locale.ROOT);
        List<ProposedToolCall> calls = new ArrayList<>();

        if (q.contains("mutual fund") || q.contains("funds")) {
            calls.add(ProposedToolCall.builder()
                    .toolName(q.contains("compare") ? "compareMutualFunds" : "getMutualFundDetails")
                    .reason("Inspect mutual fund holdings and returns")
                    .parameters(Map.of())
                    .build());
        }
        if (q.contains("last year") || q.contains("compare") || q.contains("year") || q.contains("report")) {
            calls.add(ProposedToolCall.builder()
                    .toolName("compareHistoricalPerformance")
                    .reason("Compare historical portfolio snapshots year-over-year")
                    .parameters(Map.of())
                    .build());
        }
        if (q.contains("performance") || q.contains("return") || q.contains("report") || q.contains("summary")) {
            calls.add(ProposedToolCall.builder()
                    .toolName("getPortfolioPerformance")
                    .reason("Compute current portfolio valuation and unrealized return")
                    .parameters(Map.of())
                    .build());
        }
        if (q.contains("allocation") || q.contains("breakdown") || q.contains("report")) {
            calls.add(ProposedToolCall.builder()
                    .toolName("getAssetAllocation")
                    .reason("Include asset class allocation weights")
                    .parameters(Map.of())
                    .build());
        }
        if (q.contains("transaction") || q.contains("trade")) {
            calls.add(ProposedToolCall.builder()
                    .toolName("getTransactionHistory")
                    .reason("Include portfolio transaction history")
                    .parameters(Map.of())
                    .build());
        }
        if (q.contains("report") || q.contains("pdf")) {
            calls.add(ProposedToolCall.builder()
                    .toolName("generatePerformanceReport")
                    .reason("Generate downloadable portfolio performance PDF report")
                    .parameters(Map.of())
                    .build());
        }
        if (calls.isEmpty()) {
            calls.add(ProposedToolCall.builder()
                    .toolName("getPortfolioValue")
                    .reason("Retrieve baseline portfolio valuation")
                    .parameters(Map.of())
                    .build());
        }

        return AgentToolPlan.builder()
                .goal("Execute validated multi-step wealth retrieval for: " + normalizedQuery)
                .plannerSource("DETERMINISTIC_PLANNER")
                .toolCalls(calls)
                .build();
    }

    private String resolveTargetOwner(String explicitOwner, String extractedOwner, String actorUsername) {
        if (explicitOwner != null && !explicitOwner.isBlank()) {
            return explicitOwner.trim();
        }
        if (extractedOwner != null && !extractedOwner.isBlank()) {
            return extractedOwner.trim();
        }
        if (actorUsername != null && !actorUsername.isBlank()
                && !"advisor".equalsIgnoreCase(actorUsername)
                && !"admin".equalsIgnoreCase(actorUsername)) {
            return Character.toUpperCase(actorUsername.charAt(0)) + actorUsername.substring(1);
        }
        return null;
    }

    private String resolveStepOwner(Map<String, Object> params, String defaultOwner) {
        if (params != null && params.get("owner") instanceof String stepOwner && !stepOwner.isBlank()) {
            return stepOwner.trim();
        }
        return defaultOwner;
    }

    private Map<String, Object> enrichParameters(Map<String, Object> original, ExtractedEntities entities) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (original != null) {
            merged.putAll(original);
        }
        if (entities != null) {
            if (entities.getAssetClass() != null && !"Mutual Fund".equalsIgnoreCase(entities.getAssetClass())) {
                merged.putIfAbsent("assetClass", entities.getAssetClass());
            }
            if (entities.getMarketCap() != null) {
                merged.putIfAbsent("marketCap", entities.getMarketCap());
            }
        }
        return merged;
    }

    private String generateExplanation(AgentQueryRequest request,
                                       String query,
                                       Map<String, Object> verifiedMetrics,
                                       List<ToolExecutionTrace> traces) {
        if (request.isIncludeAiExplanation() && llmService != null) {
            try {
                String metricsJson = objectMapper.writeValueAsString(verifiedMetrics);
                String userPrompt = "User Question: " + query + "\nVerified Backend Metrics JSON:\n" + metricsJson;
                return llmService.generateText(EXPLANATION_SYSTEM_PROMPT, userPrompt);
            } catch (Exception ex) {
                log.warn("LLM explanation failed; returning deterministic trace summary: {}", ex.getMessage());
            }
        }
        List<String> summaries = traces.stream()
                .map(t -> "Step " + t.getStepNumber() + " (" + t.getToolName() + "): " + t.getSummary())
                .toList();
        return String.join("\n", summaries);
    }
}
