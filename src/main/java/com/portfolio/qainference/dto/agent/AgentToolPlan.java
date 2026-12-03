package com.portfolio.qainference.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Multi-step plan proposed by either the LLM planner or deterministic fallback planner.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgentToolPlan {

    private String goal;
    private String plannerSource;
    private List<ProposedToolCall> toolCalls;
}
