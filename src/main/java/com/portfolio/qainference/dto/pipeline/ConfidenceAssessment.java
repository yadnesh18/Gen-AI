package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Confidence engine assessment determining whether deterministic execution is safe
 * or whether clarification/LLM disambiguation is required.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Confidence assessment output")
public class ConfidenceAssessment {

    public enum ConfidenceBand {
        HIGH,
        MEDIUM,
        LOW
    }

    private double score;
    private ConfidenceBand band;
    private boolean ambiguous;
    private boolean needsClarification;
    private String reason;
}
