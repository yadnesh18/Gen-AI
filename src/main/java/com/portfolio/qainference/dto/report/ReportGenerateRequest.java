package com.portfolio.qainference.dto.report;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Request to generate a portfolio performance report and downloadable PDF")
public class ReportGenerateRequest {

    @Schema(example = "Alice")
    private String owner;

    @Builder.Default
    @Schema(example = "Last 12 Months")
    private String periodLabel = "Last 12 Months";

    @Builder.Default
    private boolean includeAiSummary = true;
}
