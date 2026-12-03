package com.portfolio.qainference.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Audit trail entry capturing permission checks and wealth service executions.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "audit_logs")
public class AuditLogDocument {

    @Id
    private String id;

    private Instant timestamp;
    private String actor;
    private String role;
    private String action;
    private String intent;
    private String resourceOwner;
    private boolean allowed;
    private String details;
}
