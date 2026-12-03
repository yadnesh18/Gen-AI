package com.portfolio.qainference.controller;

import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.model.AuditLogDocument;
import com.portfolio.qainference.repository.AuditLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Exposes security context inspection and role-restricted audit logs.
 */
@RestController
@RequestMapping("/api/v1/security")
@Tag(name = "Security & Audit", description = "RBAC context verification and audit log inspection")
public class SecurityController {

    private final AuditLogRepository auditLogRepository;

    public SecurityController(ObjectProvider<AuditLogRepository> auditLogRepositoryProvider) {
        this.auditLogRepository = auditLogRepositoryProvider.getIfAvailable();
    }

    @Operation(summary = "Inspect resolved caller security context")
    @GetMapping(value = "/context", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> getSecurityContext(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        String actor = (userId != null && !userId.isBlank()) ? userId.trim() : "system-default";
        String role = (userRole != null && !userRole.isBlank()) ? userRole.trim() : "ROLE_ADVISOR";
        return ResponseEntity.ok(Map.of("userId", actor, "role", role));
    }

    @Operation(summary = "Retrieve audit logs (ROLE_ADVISOR or ROLE_ADMIN only)")
    @GetMapping(value = "/audit-logs", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<AuditLogDocument>> listAuditLogs(
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        if (!"ROLE_ADVISOR".equalsIgnoreCase(userRole) && !"ROLE_ADMIN".equalsIgnoreCase(userRole)) {
            throw new UnauthorizedAccessException("Audit logs require ROLE_ADVISOR or ROLE_ADMIN.");
        }
        if (auditLogRepository == null) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(auditLogRepository.findAll());
    }
}
