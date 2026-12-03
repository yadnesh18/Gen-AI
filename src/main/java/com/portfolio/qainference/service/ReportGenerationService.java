package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioHolding;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.report.PortfolioReportResponse;
import com.portfolio.qainference.dto.report.ReportGenerateRequest;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import com.portfolio.qainference.model.ReportDocument;
import com.portfolio.qainference.repository.ReportRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates structured portfolio performance reports and downloadable PDF documents
 * grounded strictly in deterministic backend calculations.
 */
@Slf4j
@Service
public class ReportGenerationService {

    private static final String REPORT_SYSTEM_PROMPT = """
            You are a Wealth Management Report Writer.
            Write a concise 2-paragraph executive performance summary using ONLY the verified metrics provided.
            Never invent figures or recommend specific securities to buy/sell.
            """;

    private static final List<Color> CHART_COLORS = List.of(
            new Color(37, 99, 235),
            new Color(16, 185, 129),
            new Color(245, 158, 11),
            new Color(139, 92, 246)
    );

    private final PortfolioService portfolioService;
    private final MutualFundService mutualFundService;
    private final PermissionValidator permissionValidator;
    private final ReportRepository reportRepository;
    private final LlmService llmService;
    private final ObjectMapper objectMapper;

    private final Map<String, ReportDocument> inMemoryReports = new ConcurrentHashMap<>();

    @Autowired
    public ReportGenerationService(PortfolioService portfolioService,
                                   MutualFundService mutualFundService,
                                   PermissionValidator permissionValidator,
                                   ObjectProvider<ReportRepository> reportRepositoryProvider,
                                   @Autowired(required = false) LlmService llmService,
                                   ObjectMapper objectMapper) {
        this.portfolioService = portfolioService;
        this.mutualFundService = mutualFundService;
        this.permissionValidator = permissionValidator;
        this.reportRepository = reportRepositoryProvider.getIfAvailable();
        this.llmService = llmService;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    /**
     * Generates and stores a portfolio performance report for the authorized target owner.
     */
    public PortfolioReportResponse generateReport(ReportGenerateRequest request,
                                                  String actorUsername,
                                                  String actorRole) {
        String targetOwner = resolveOwner(request.getOwner(), actorUsername);
        permissionValidator.validate(actorUsername, actorRole, targetOwner, PortfolioIntent.PORTFOLIO_SUMMARY);

        String periodLabel = (request.getPeriodLabel() != null && !request.getPeriodLabel().isBlank())
                ? request.getPeriodLabel().trim()
                : "Last 12 Months";
        String reportId = "rpt-" + UUID.randomUUID().toString().substring(0, 8);

        PortfolioExecutionResult portfolio = portfolioService.execute(PortfolioExecutionRequest.builder()
                .requestId(reportId)
                .intent(PortfolioIntent.PORTFOLIO_SUMMARY)
                .entities(Map.of())
                .filters(targetOwner != null ? Map.of("owner", targetOwner) : Map.of())
                .currency("USD")
                .includeBreakdown(true)
                .build());

        List<MutualFundDocument> mutualFunds = mutualFundService.findMutualFunds(targetOwner, null);
        List<PortfolioSnapshotDocument> snapshots = portfolioService.getHistoricalSnapshots(targetOwner).stream()
                .sorted(Comparator.comparingInt(PortfolioSnapshotDocument::getYear).reversed())
                .toList();

        List<String> highlights = buildHighlights(portfolio, mutualFunds, snapshots);
        String aiSummary = generateAiNarrative(request.isIncludeAiSummary(), targetOwner, periodLabel, portfolio, highlights);

        String title = (targetOwner != null ? targetOwner + " " : "") + "Portfolio Performance Report (" + periodLabel + ")";
        String pdfUrl = "/api/v1/reports/" + reportId + "/pdf";
        Instant now = Instant.now();

        ReportDocument doc = ReportDocument.builder()
                .reportId(reportId)
                .owner(targetOwner != null ? targetOwner : "ALL")
                .title(title)
                .periodLabel(periodLabel)
                .generatedAt(now)
                .generatedBy(actorUsername != null && !actorUsername.isBlank() ? actorUsername : "system-default")
                .totalValue(portfolio.getTotalValue())
                .totalCostBasis(portfolio.getTotalCostBasis())
                .unrealizedGain(portfolio.getUnrealizedGain())
                .returnPct(portfolio.getReturnPct())
                .assetAllocationPct(portfolio.getBreakdownByAssetClass())
                .keyHighlights(highlights)
                .aiSummary(aiSummary)
                .pdfDownloadUrl(pdfUrl)
                .build();

        saveReport(doc);

        return PortfolioReportResponse.builder()
                .reportId(reportId)
                .owner(doc.getOwner())
                .title(title)
                .periodLabel(periodLabel)
                .generatedAt(now)
                .totalValue(portfolio.getTotalValue())
                .totalCostBasis(portfolio.getTotalCostBasis())
                .unrealizedGain(portfolio.getUnrealizedGain())
                .returnPct(portfolio.getReturnPct())
                .assetAllocationPct(portfolio.getBreakdownByAssetClass())
                .holdings(portfolio.getHoldings())
                .mutualFunds(mutualFunds)
                .historicalSnapshots(snapshots)
                .keyHighlights(highlights)
                .aiSummary(aiSummary)
                .pdfDownloadUrl(pdfUrl)
                .build();
    }

    /**
     * Lists generated reports accessible to the requesting actor.
     */
    public List<ReportDocument> listReports(String actorUsername, String actorRole) {
        List<ReportDocument> all = loadAllReports();
        if ("ROLE_ADVISOR".equalsIgnoreCase(actorRole) || "ROLE_ADMIN".equalsIgnoreCase(actorRole)
                || actorUsername == null || actorUsername.isBlank()) {
            return all;
        }
        return all.stream()
                .filter(r -> r.getOwner().equalsIgnoreCase(actorUsername)
                        || r.getOwner().replace(" ", ".").equalsIgnoreCase(actorUsername))
                .toList();
    }

    /**
     * Renders a downloadable PDF binary for {@code reportId} after enforcing permissions.
     */
    public byte[] renderReportPdf(String reportId, String actorUsername, String actorRole) throws IOException {
        ReportDocument doc = findReport(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + reportId));

        String targetOwner = "ALL".equalsIgnoreCase(doc.getOwner()) ? null : doc.getOwner();
        permissionValidator.validate(actorUsername, actorRole, targetOwner, PortfolioIntent.PORTFOLIO_SUMMARY);

        PortfolioExecutionResult portfolio = portfolioService.execute(PortfolioExecutionRequest.builder()
                .requestId(reportId)
                .intent(PortfolioIntent.PORTFOLIO_SUMMARY)
                .entities(Map.of())
                .filters(targetOwner != null ? Map.of("owner", targetOwner) : Map.of())
                .currency("USD")
                .includeBreakdown(true)
                .build());

        return buildPdfBytes(doc, portfolio.getHoldings());
    }

    private byte[] buildPdfBytes(ReportDocument doc, List<PortfolioHolding> holdings) throws IOException {
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.LETTER);
            pdf.addPage(page);

            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            try (PDPageContentStream cs = new PDPageContentStream(pdf, page)) {
                float margin = 48f;
                float y = 740f;

                // Header banner
                cs.setNonStrokingColor(new Color(30, 58, 138));
                cs.addRect(margin, y - 10, 516f, 44f);
                cs.fill();

                cs.beginText();
                cs.setNonStrokingColor(Color.WHITE);
                cs.setFont(bold, 15);
                cs.newLineAtOffset(margin + 12f, y + 10f);
                cs.showText(asciiSafe(doc.getTitle()));
                cs.endText();

                y -= 32f;
                cs.setNonStrokingColor(Color.DARK_GRAY);
                String meta = String.format("Report ID: %s  |  Owner: %s  |  Period: %s  |  Generated: %s",
                        doc.getReportId(), doc.getOwner(), doc.getPeriodLabel(),
                        DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC).format(doc.getGeneratedAt()));
                y = drawLine(cs, regular, 9.5f, margin, y, meta);

                // KPI Summary
                y -= 14f;
                y = drawLine(cs, bold, 12f, margin, y, "Executive Performance Metrics (Deterministic)");
                String kpiLine = String.format(
                        "Total Value: $%s   |   Cost Basis: $%s   |   Unrealized Gain: $%s   |   Return: %s%%",
                        doc.getTotalValue(), doc.getTotalCostBasis(), doc.getUnrealizedGain(), doc.getReturnPct());
                y = drawLine(cs, regular, 10f, margin, y - 4f, kpiLine);

                // Asset Allocation Chart
                if (doc.getAssetAllocationPct() != null && !doc.getAssetAllocationPct().isEmpty()) {
                    y -= 16f;
                    y = drawLine(cs, bold, 12f, margin, y, "Asset Allocation Breakdown");
                    int colorIdx = 0;
                    for (Map.Entry<String, BigDecimal> entry : doc.getAssetAllocationPct().entrySet()) {
                        y -= 16f;
                        Color barColor = CHART_COLORS.get(colorIdx % CHART_COLORS.size());
                        colorIdx++;
                        float barWidth = Math.max(4f, entry.getValue().floatValue() * 3.0f);

                        cs.setNonStrokingColor(Color.DARK_GRAY);
                        cs.beginText();
                        cs.setFont(regular, 9.5f);
                        cs.newLineAtOffset(margin, y);
                        cs.showText(asciiSafe(String.format("%-15s %6s%%", entry.getKey(), entry.getValue())));
                        cs.endText();

                        cs.setNonStrokingColor(barColor);
                        cs.addRect(margin + 145f, y - 2f, barWidth, 10f);
                        cs.fill();
                    }
                    cs.setNonStrokingColor(Color.DARK_GRAY);
                }

                // Holdings Table
                y -= 24f;
                y = drawLine(cs, bold, 12f, margin, y, "Portfolio Holdings");
                y = drawLine(cs, bold, 9f, margin, y - 4f,
                        String.format("%-8s %-26s %-14s %-12s %-12s %s",
                                "Symbol", "Name", "Asset Class", "Market Cap", "Purchase", "Market Value"));

                int maxRows = Math.min(holdings.size(), 8);
                for (int i = 0; i < maxRows; i++) {
                    PortfolioHolding h = holdings.get(i);
                    String name = h.getName().length() > 24 ? h.getName().substring(0, 21) + "..." : h.getName();
                    String row = String.format("%-8s %-26s %-14s %-12s %-12s $%s",
                            h.getSymbol(), name, h.getAssetClass(), h.getMarketCap(),
                            h.getPurchaseDate(), h.getMarketValue());
                    y = drawLine(cs, regular, 8.5f, margin, y - 2f, row);
                }

                // Highlights & AI Narrative
                y -= 18f;
                y = drawLine(cs, bold, 12f, margin, y, "AI-Written Performance Summary");
                for (String wrappedLine : wrapText(doc.getAiSummary(), 92)) {
                    if (y < 60f) {
                        break;
                    }
                    y = drawLine(cs, regular, 9.5f, margin, y - 2f, wrappedLine);
                }
            }

            pdf.save(out);
            return out.toByteArray();
        }
    }

    private float drawLine(PDPageContentStream cs,
                           PDType1Font font,
                           float fontSize,
                           float x,
                           float y,
                           String text) throws IOException {
        cs.beginText();
        cs.setFont(font, fontSize);
        cs.newLineAtOffset(x, y);
        cs.showText(asciiSafe(text));
        cs.endText();
        return y - (fontSize + 5f);
    }

    private List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return lines;
        }
        for (String paragraph : text.split("\\r?\\n")) {
            String[] words = paragraph.trim().split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (current.length() + word.length() + 1 > maxWidth) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    if (!current.isEmpty()) {
                        current.append(' ');
                    }
                    current.append(word);
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
        }
        return lines;
    }

    private String asciiSafe(String input) {
        if (input == null) {
            return "";
        }
        return input.replace('\u2014', '-').replace('\u2013', '-').replaceAll("[^\\x20-\\x7E]", " ");
    }

    private List<String> buildHighlights(PortfolioExecutionResult portfolio,
                                         List<MutualFundDocument> mutualFunds,
                                         List<PortfolioSnapshotDocument> snapshots) {
        List<String> highlights = new ArrayList<>();
        highlights.add(String.format("Holdings total $%s across %d position(s) with %s%% unrealized return.",
                portfolio.getTotalValue(), portfolio.getMatchedHoldingsCount(), portfolio.getReturnPct()));
        if (!mutualFunds.isEmpty()) {
            highlights.add(String.format("%d mutual fund position(s) tracked for the portfolio.", mutualFunds.size()));
        }
        if (snapshots.size() >= 2) {
            PortfolioSnapshotDocument latest = snapshots.get(0);
            PortfolioSnapshotDocument prior = snapshots.get(1);
            BigDecimal delta = latest.getTotalValue().subtract(prior.getTotalValue());
            highlights.add(String.format("YoY snapshot change (%d -> %d): $%s.", prior.getYear(), latest.getYear(), delta));
        }
        return highlights;
    }

    private String generateAiNarrative(boolean includeAiSummary,
                                       String targetOwner,
                                       String periodLabel,
                                       PortfolioExecutionResult portfolio,
                                       List<String> highlights) {
        if (includeAiSummary && llmService != null) {
            try {
                String json = objectMapper.writeValueAsString(Map.of(
                        "owner", targetOwner != null ? targetOwner : "ALL",
                        "period", periodLabel,
                        "totalValue", portfolio.getTotalValue(),
                        "totalCostBasis", portfolio.getTotalCostBasis(),
                        "unrealizedGain", portfolio.getUnrealizedGain(),
                        "returnPct", portfolio.getReturnPct(),
                        "allocation", portfolio.getBreakdownByAssetClass(),
                        "highlights", highlights));
                return llmService.generateText(REPORT_SYSTEM_PROMPT, json);
            } catch (Exception ex) {
                log.warn("LLM unavailable for report narrative; using deterministic highlights: {}", ex.getMessage());
            }
        }
        return String.join(" ", highlights);
    }

    private void saveReport(ReportDocument doc) {
        inMemoryReports.put(doc.getReportId(), doc);
        if (reportRepository != null) {
            try {
                reportRepository.save(doc);
            } catch (Exception ex) {
                log.debug("MongoDB report save unavailable; stored in memory: {}", ex.getMessage());
            }
        }
    }

    private Optional<ReportDocument> findReport(String reportId) {
        if (inMemoryReports.containsKey(reportId)) {
            return Optional.of(inMemoryReports.get(reportId));
        }
        if (reportRepository != null) {
            try {
                return reportRepository.findByReportId(reportId);
            } catch (Exception ex) {
                log.debug("MongoDB report lookup failed: {}", ex.getMessage());
            }
        }
        return Optional.empty();
    }

    private List<ReportDocument> loadAllReports() {
        if (reportRepository != null) {
            try {
                List<ReportDocument> dbReports = reportRepository.findAllByOrderByGeneratedAtDesc();
                if (!dbReports.isEmpty()) {
                    return dbReports;
                }
            } catch (Exception ex) {
                log.debug("MongoDB report listing unavailable; using in-memory store: {}", ex.getMessage());
            }
        }
        return inMemoryReports.values().stream()
                .sorted(Comparator.comparing(ReportDocument::getGeneratedAt).reversed())
                .toList();
    }

    private String resolveOwner(String explicitOwner, String actorUsername) {
        if (explicitOwner != null && !explicitOwner.isBlank()) {
            return explicitOwner.trim();
        }
        if (actorUsername != null && !actorUsername.isBlank()
                && !"advisor".equalsIgnoreCase(actorUsername)
                && !"admin".equalsIgnoreCase(actorUsername)) {
            return Character.toUpperCase(actorUsername.charAt(0)) + actorUsername.substring(1);
        }
        return null;
    }
}
