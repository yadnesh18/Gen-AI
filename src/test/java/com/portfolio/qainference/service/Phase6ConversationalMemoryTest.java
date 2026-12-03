package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.agent.AgentQueryRequest;
import com.portfolio.qainference.dto.agent.AgentQueryResponse;
import com.portfolio.qainference.dto.agent.ToolExecutionTrace;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.model.ConversationDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase6ConversationalMemoryTest {

    private ConversationalMemoryService memoryService;
    private AgentOrchestrationService orchestrationService;

    @BeforeEach
    void setUp() {
        memoryService = new ConversationalMemoryService(new EmptyProvider<>(), 2);
        WealthToolRegistry toolRegistry = new WealthToolRegistry(
                new PortfolioService(),
                new MutualFundService(new EmptyProvider<>()),
                new TransactionService(new EmptyProvider<>())
        );
        PermissionValidator permissionValidator = new PermissionValidator(new EmptyProvider<>(), new EmptyProvider<>());

        orchestrationService = new AgentOrchestrationService(
                new TextNormalizationService(),
                new EntityExtractionService(),
                new FilterExtractionService(),
                permissionValidator,
                toolRegistry,
                new PromptSanitizer(),
                null,
                new ObjectMapper(),
                memoryService
        );
    }

    @Test
    void multiTurnFollowUps_resolveHistoricalAndComparisonContext() {
        String sessionId = "sess-alice-01";

        AgentQueryResponse turn1 = orchestrationService.executeAgentQuery(
                AgentQueryRequest.builder()
                        .query("Show my portfolio value.")
                        .sessionId(sessionId)
                        .useLlmPlanner(false)
                        .includeAiExplanation(false)
                        .build(),
                "alice", "ROLE_USER");
        assertThat(turn1.getTargetOwner()).isEqualTo("Alice");
        assertThat(turn1.getVerifiedMetrics()).containsKey("portfolioTotalValue");

        AgentQueryResponse turn2 = orchestrationService.executeAgentQuery(
                AgentQueryRequest.builder()
                        .query("What about last year?")
                        .sessionId(sessionId)
                        .useLlmPlanner(false)
                        .includeAiExplanation(false)
                        .build(),
                "alice", "ROLE_USER");
        assertThat(turn2.getResolvedQuery()).containsIgnoringCase("last year").contains("Alice");
        assertThat(turn2.getTraces()).extracting(ToolExecutionTrace::getToolName)
                .contains("compareHistoricalPerformance");

        AgentQueryResponse turn3 = orchestrationService.executeAgentQuery(
                AgentQueryRequest.builder()
                        .query("Compare both.")
                        .sessionId(sessionId)
                        .useLlmPlanner(false)
                        .includeAiExplanation(false)
                        .build(),
                "alice", "ROLE_USER");
        assertThat(turn3.getResolvedQuery()).containsIgnoringCase("Compare current and previous year");
        assertThat(turn3.getVerifiedMetrics()).containsKey("historicalComparison");
    }

    @Test
    void sessionIsolation_preventsOtherUserFromReadingOrWritingSession() {
        memoryService.recordInteraction(
                "sess-alice-private", "alice", "Show my portfolio value",
                "Show my portfolio value", PortfolioIntent.GET_PORTFOLIO_VALUE,
                "Alice", Map.of(), "Total value is $159,965.00");

        assertThatThrownBy(() -> memoryService.getSession("sess-alice-private", "bob"))
                .isInstanceOf(UnauthorizedAccessException.class);

        assertThatThrownBy(() -> memoryService.resolveFollowUpQuery("sess-alice-private", "bob", "What about last year?"))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void maxTurnsLimit_boundsStoredConversationHistory() {
        String sessionId = "sess-bounded";
        for (int i = 1; i <= 4; i++) {
            memoryService.recordInteraction(
                    sessionId, "alice", "Query " + i, "Query " + i,
                    PortfolioIntent.GET_PORTFOLIO_VALUE, "Alice", Map.of(), "Reply " + i);
        }
        ConversationDocument doc = memoryService.getSession(sessionId, "alice");
        // maxTurns = 2 -> max 4 messages (2 user + 2 assistant)
        assertThat(doc.getTurns()).hasSize(4);
        assertThat(doc.getTurns().get(0).getContent()).isEqualTo("Query 3");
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
