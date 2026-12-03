package com.portfolio.qainference.dto.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for the multi-step agentic wealth orchestration endpoint.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Multi-step agentic wealth management query request")
public class AgentQueryRequest {

    @NotBlank(message = "query must not be blank")
    @Size(max = 2000, message = "query must not exceed 2000 characters")
    @Schema(example = "Compare my mutual fund investments over the last year and generate a performance report.")
    private String query;

    @Schema(description = "Optional explicit target portfolio owner; falls back to query extraction or authenticated actor", example = "Alice")
    private String owner;

    @Schema(description = "Optional conversation session identifier", example = "sess-alice-01")
    private String sessionId;

    @Builder.Default
    @Schema(description = "Allow LLM to propose multi-step tool calls before backend validation", example = "true")
    private boolean useLlmPlanner = true;

    @Builder.Default
    @Schema(description = "Generate an AI narrative grounded strictly in verified backend metrics", example = "true")
    private boolean includeAiExplanation = true;
}
