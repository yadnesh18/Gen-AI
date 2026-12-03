package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.insights.InsightsRequest;
import com.portfolio.qainference.dto.insights.InsightsResponse;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Phase7InsightsTest {

    private LlmService mockedLlm;
    private FinancialInsightsService insightsService;

    @BeforeEach
    void setUp() {
        mockedLlm = mock(LlmService.class);
        insightsService = new FinancialInsightsService(
                new PortfolioService(),
                new MutualFundService(new EmptyProvider<>()),
                new PermissionValidator(new EmptyProvider<>(), new EmptyProvider<>()),
                mockedLlm,
                new ObjectMapper()
        );
    }

    @Test
    void analyze_separatesDeterministicMetricsFromAiInterpretation() {
        when(mockedLlm.generateText(anyString(), anyString()))
                .thenReturn("1. Performance: Positive unrealized gain.\n2. Risk: Equity concentration is above 65%.");

        InsightsResponse response = insightsService.analyze(
                InsightsRequest.builder().owner("Alice").focusArea("ALL").includeAiInterpretation(true).build(),
                "alice", "ROLE_USER");

        assertThat(response.getOwner()).isEqualTo("Alice");
        assertThat(response.getFactualMetrics()).containsKeys(
                "totalHoldingsValue", "unrealizedGain", "portfolioReturnPct",
                "assetAllocationPct", "mutualFundCount", "yoySnapshotGrowthPct");
        assertThat((BigDecimal) response.getFactualMetrics().get("totalHoldingsValue"))
                .isGreaterThan(BigDecimal.ZERO);
        assertThat(response.getObservations()).isNotEmpty();
        assertThat(response.getAiInterpretation()).contains("Performance");
        assertThat(response.getDisclaimer()).contains("not personalized investment advice");
    }

    @Test
    void analyze_enforcesUserPermissionIsolation() {
        assertThatThrownBy(() -> insightsService.analyze(
                InsightsRequest.builder().owner("Alice").build(),
                "bob", "ROLE_USER"))
                .isInstanceOf(UnauthorizedAccessException.class);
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
