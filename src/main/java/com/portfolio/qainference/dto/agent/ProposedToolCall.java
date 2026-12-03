package com.portfolio.qainference.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * A single backend tool invocation proposed by the planner and subject to
 * strict backend whitelist and permission validation.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProposedToolCall {

    private String toolName;
    private String reason;
    private Map<String, Object> parameters;
}
