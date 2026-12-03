package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.report.PortfolioReportResponse;
import com.portfolio.qainference.dto.report.ReportGenerateRequest;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Phase8ReportGenerationTest {

    private LlmService mockedLlm;
    private ReportGenerationService reportService;

    @BeforeEach
    void setUp() {
        mockedLlm = mock(LlmService.class);
        reportService = new ReportGenerationService(
                new PortfolioService(),
                new MutualFundService(new EmptyProvider<>()),
                new PermissionValidator(new EmptyProvider<>(), new EmptyProvider<>()),
                new EmptyProvider<>(),
                mockedLlm,
                new ObjectMapper()
        );
    }

    @Test
    void generateAndRenderPdf_createsValidPdfWithVerifiedMetrics() throws Exception {
        when(mockedLlm.generateText(anyString(), anyString()))
                .thenReturn("Alice's portfolio achieved solid growth across Large Cap Equities.");

        PortfolioReportResponse response = reportService.generateReport(
                ReportGenerateRequest.builder()
                        .owner("Alice")
                        .periodLabel("Last 12 Months")
                        .includeAiSummary(true)
                        .build(),
                "alice", "ROLE_USER");

        assertThat(response.getReportId()).startsWith("rpt-");
        assertThat(response.getPdfDownloadUrl()).isEqualTo("/api/v1/reports/" + response.getReportId() + "/pdf");
        assertThat(response.getHoldings()).isNotEmpty();
        assertThat(response.getAssetAllocationPct()).containsKey("Equity");
        assertThat(response.getAiSummary()).contains("Alice's portfolio");

        byte[] pdfBytes = reportService.renderReportPdf(response.getReportId(), "alice", "ROLE_USER");
        assertThat(pdfBytes).isNotEmpty();
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

        try (PDDocument parsed = Loader.loadPDF(pdfBytes)) {
            String extracted = new PDFTextStripper().getText(parsed);
            assertThat(extracted).contains("Alice Portfolio Performance Report");
            assertThat(extracted).contains("Asset Allocation Breakdown");
            assertThat(extracted).contains("AAPL");
        }
    }

    @Test
    void downloadPdf_blocksUnauthorizedUser() {
        PortfolioReportResponse response = reportService.generateReport(
                ReportGenerateRequest.builder().owner("Alice").includeAiSummary(false).build(),
                "alice", "ROLE_USER");

        assertThatThrownBy(() -> reportService.renderReportPdf(response.getReportId(), "bob", "ROLE_USER"))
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
