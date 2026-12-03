package com.portfolio.qainference.dto.pipeline;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Structured JSON response produced by the LLM when resolving ambiguous
 * or low-confidence wealth queries.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LlmDisambiguationResponse {

    private PortfolioIntent resolvedIntent;
    private boolean clarificationNeeded;
    private String clarificationQuestion;
    private String explanation;
}
