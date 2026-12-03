package com.portfolio.qainference.dto.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execution audit trace for a single validated tool invocation.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ToolExecutionTrace {

    private int stepNumber;
    private String toolName;
    private boolean validated;
    private String status;
    private long executionTimeMs;
    private String summary;
    private Object data;
}
