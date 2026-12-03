package com.portfolio.qainference.dto.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Complete response from the multi-step Agentic Orchestration Service.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Agentic multi-step wealth orchestration response")
public class AgentQueryResponse {

    private String requestId;
    private String sessionId;
    private String resolvedQuery;
    private String status;
    private String actor;
    private String targetOwner;
    private AgentToolPlan plan;
    private List<ToolExecutionTrace> traces;
    private Map<String, Object> verifiedMetrics;
    private String aiExplanation;
    private String disclaimer;
}
