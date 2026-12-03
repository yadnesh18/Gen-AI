package com.portfolio.qainference.controller;

import com.portfolio.qainference.dto.report.PortfolioReportResponse;
import com.portfolio.qainference.dto.report.ReportGenerateRequest;
import com.portfolio.qainference.model.ReportDocument;
import com.portfolio.qainference.service.ReportGenerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

/**
 * Exposes portfolio performance report generation, listing, and PDF download endpoints.
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Portfolio Reports", description = "AI-assisted portfolio performance reports and downloadable PDF generation")
public class ReportController {

    private final ReportGenerationService reportService;

    @Operation(summary = "Generate a portfolio performance report")
    @PostMapping(
            value = "/generate",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PortfolioReportResponse> generateReport(
            @RequestBody(required = false) ReportGenerateRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        ReportGenerateRequest effective = request != null ? request : new ReportGenerateRequest();
        return ResponseEntity.ok(reportService.generateReport(effective, userId, userRole));
    }

    @Operation(summary = "List generated reports accessible to the caller")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ReportDocument>> listReports(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        return ResponseEntity.ok(reportService.listReports(userId, userRole));
    }

    @Operation(summary = "Download a generated portfolio performance report as PDF")
    @GetMapping(value = "/{reportId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable String reportId,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) throws IOException {
        byte[] pdfBytes = reportService.renderReportPdf(reportId, userId, userRole);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("portfolio-report-" + reportId + ".pdf")
                .build());
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
