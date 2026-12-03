package com.portfolio.qainference.dto.pipeline;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of permission validation for a wealth query or tool invocation.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Permission validation result")
public class PermissionValidationResult {

    private String actor;
    private String role;
    private String targetOwner;
    private boolean allowed;
    private String reason;
}
