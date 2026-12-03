package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for the end-to-end natural-language portfolio query pipeline.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Inbound natural-language query for the portfolio NLP pipeline")
public class PipelineQueryRequest {

    @NotBlank(message = "query must not be blank")
    @Size(max = 2000, message = "query must not exceed 2000 characters")
    @Schema(
            description = "Natural-language portfolio question",
            example = "What's the total portfolio value for Large-Cap Equities bought after 2024-01-01 owned by Alice?",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String query;

    @Builder.Default
    @Schema(
            description = "Whether to also generate a natural-language summary via the LLM inference service",
            example = "false"
    )
    private boolean includeAiSummary = false;
}
