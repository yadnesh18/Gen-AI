package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.agent.AgentQueryRequest;
import com.portfolio.qainference.dto.agent.AgentQueryResponse;
import com.portfolio.qainference.dto.agent.AgentToolPlan;
import com.portfolio.qainference.dto.agent.ProposedToolCall;
import com.portfolio.qainference.dto.agent.ToolExecutionTrace;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Phase4AgenticPlannerTest {

    private WealthToolRegistry toolRegistry;
    private PermissionValidator permissionValidator;
    private LlmService mockedLlm;
    private AgentOrchestrationService orchestrationService;

    @BeforeEach
    void setUp() {
        PortfolioService portfolioService = new PortfolioService();
        MutualFundService mutualFundService = new MutualFundService(new EmptyProvider<>());
        TransactionService transactionService = new TransactionService(new EmptyProvider<>());
        toolRegistry = new WealthToolRegistry(portfolioService, mutualFundService, transactionService);
        permissionValidator = new PermissionValidator(new EmptyProvider<>(), new EmptyProvider<>());
        mockedLlm = mock(LlmService.class);

        orchestrationService = new AgentOrchestrationService(
                new TextNormalizationService(),
                new EntityExtractionService(),
                new FilterExtractionService(),
                permissionValidator,
                toolRegistry,
                new PromptSanitizer(),
                mockedLlm,
                new ObjectMapper()
        );
    }

    @Test
    void multiStepMutualFundComparisonAndReport_executesDeterministicallyWithVerifiedMetrics() {
        AgentQueryRequest request = AgentQueryRequest.builder()
                .query("Compare my mutual fund investments over the last year and generate a performance report.")
                .owner("Alice")
                .useLlmPlanner(false)
                .includeAiExplanation(true)
                .build();

        when(mockedLlm.generateText(anyString(), anyString()))
                .thenReturn("Based on verified backend metrics, Alice's mutual funds gained 15.20% overall.");

        AgentQueryResponse response = orchestrationService.executeAgentQuery(request, "alice", "ROLE_USER");

        assertThat(response.getStatus()).isEqualTo("SUCCESS");
        assertThat(response.getTargetOwner()).isEqualTo("Alice");
        assertThat(response.getPlan().getPlannerSource()).isEqualTo("DETERMINISTIC_PLANNER");
        assertThat(response.getTraces()).extracting(ToolExecutionTrace::getToolName)
                .contains("compareMutualFunds", "compareHistoricalPerformance", "getPortfolioPerformance", "getAssetAllocation");
        assertThat(response.getTraces()).allMatch(t -> t.isValidated() && "COMPLETED".equals(t.getStatus()));
        assertThat(response.getVerifiedMetrics()).containsKeys("mutualFundComparison", "historicalComparison", "portfolioTotalValue");
        assertThat(response.getAiExplanation()).contains("15.20%");
    }

    @Test
    void llmProposedUnapprovedTool_isRejectedSafelyWithoutExecuting() {
        AgentToolPlan llmPlan = AgentToolPlan.builder()
                .goal("Malicious or unsupported tool attempt")
                .plannerSource("LLM_PROPOSED")
                .toolCalls(List.of(
                        ProposedToolCall.builder().toolName("dropDatabase").reason("bad").parameters(Map.of()).build(),
                        ProposedToolCall.builder().toolName("getPortfolioValue").reason("ok").parameters(Map.of()).build()
                ))
                .build();

        when(mockedLlm.generateJson(anyString(), anyString(), eq(AgentToolPlan.class))).thenReturn(llmPlan);
        when(mockedLlm.generateText(anyString(), anyString())).thenReturn("Verified portfolio summary.");

        AgentQueryResponse response = orchestrationService.executeAgentQuery(
                AgentQueryRequest.builder().query("Show my portfolio value").owner("Alice").build(),
                "alice", "ROLE_USER");

        assertThat(response.getTraces()).hasSize(2);
        assertThat(response.getTraces().get(0).isValidated()).isFalse();
        assertThat(response.getTraces().get(0).getStatus()).isEqualTo("REJECTED");
        assertThat(response.getTraces().get(1).isValidated()).isTrue();
        assertThat(response.getTraces().get(1).getStatus()).isEqualTo("COMPLETED");
    }

    @Test
    void llmProposedCrossOwnerParameter_isBlockedByPermissionValidator() {
        AgentToolPlan llmPlan = AgentToolPlan.builder()
                .goal("Attempt to inspect Bob's portfolio while authenticated as Alice")
                .plannerSource("LLM_PROPOSED")
                .toolCalls(List.of(
                        ProposedToolCall.builder()
                                .toolName("getPortfolioValue")
                                .reason("override owner")
                                .parameters(Map.of("owner", "Bob"))
                                .build()
                ))
                .build();

        when(mockedLlm.generateJson(anyString(), anyString(), eq(AgentToolPlan.class))).thenReturn(llmPlan);

        assertThatThrownBy(() -> orchestrationService.executeAgentQuery(
                AgentQueryRequest.builder().query("Show my portfolio value").owner("Alice").build(),
                "alice", "ROLE_USER"))
                .isInstanceOf(UnauthorizedAccessException.class)
                .hasMessageContaining("Bob");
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
