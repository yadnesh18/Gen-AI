package com.portfolio.qainference.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.report.PortfolioReportResponse;
import com.portfolio.qainference.dto.report.ReportGenerateRequest;
import com.portfolio.qainference.model.ReportDocument;
import com.portfolio.qainference.service.ReportGenerationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReportController.class)
class ReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ReportGenerationService reportService;

    @Test
    void generateListAndDownloadPdf_succeedCleanly() throws Exception {
        PortfolioReportResponse res = PortfolioReportResponse.builder()
                .reportId("rpt-999")
                .owner("Alice")
                .title("Alice Portfolio Performance Report (Last 12 Months)")
                .totalValue(new BigDecimal("159965.00"))
                .pdfDownloadUrl("/api/v1/reports/rpt-999/pdf")
                .build();

        when(reportService.generateReport(any(), any(), any())).thenReturn(res);
        when(reportService.listReports(any(), any())).thenReturn(List.of(
                ReportDocument.builder().reportId("rpt-999").owner("Alice").title(res.getTitle()).build()));
        when(reportService.renderReportPdf(eq("rpt-999"), any(), any())).thenReturn("%PDF-1.4 mock".getBytes());

        mockMvc.perform(post("/api/v1/reports/generate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReportGenerateRequest.builder().owner("Alice").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportId").value("rpt-999"));

        mockMvc.perform(get("/api/v1/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reportId").value("rpt-999"));

        mockMvc.perform(get("/api/v1/reports/rpt-999/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"portfolio-report-rpt-999.pdf\""));
    }
}
