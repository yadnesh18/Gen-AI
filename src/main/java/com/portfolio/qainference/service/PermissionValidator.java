package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.PermissionValidationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.model.AuditLogDocument;
import com.portfolio.qainference.model.WealthUser;
import com.portfolio.qainference.repository.AuditLogRepository;
import com.portfolio.qainference.repository.WealthUserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Enforces owner-level and role-based access control before executing wealth operations
 * and records audit log entries when MongoDB is available.
 */
@Slf4j
@Service
public class PermissionValidator {

    private static final Map<String, List<String>> DEFAULT_ROLE_OWNERS = Map.of(
            "alice", List.of("Alice"),
            "bob", List.of("Bob"),
            "john doe", List.of("John Doe"),
            "sarah", List.of("Sarah")
    );

    private final WealthUserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public PermissionValidator(ObjectProvider<WealthUserRepository> userRepositoryProvider,
                               ObjectProvider<AuditLogRepository> auditLogRepositoryProvider) {
        this.userRepository = userRepositoryProvider.getIfAvailable();
        this.auditLogRepository = auditLogRepositoryProvider.getIfAvailable();
    }

    /**
     * Validates access for {@code actorUsername} against {@code targetOwner}.
     * When {@code actorUsername} is null/blank (legacy unauthenticated calls), defaults to advisor demo access
     * so existing backward-compatible callers keep working while explicit user identities are strictly isolated.
     */
    public PermissionValidationResult validate(String actorUsername,
                                               String actorRole,
                                               String targetOwner,
                                               PortfolioIntent intent) {
        if (actorUsername == null || actorUsername.isBlank()) {
            PermissionValidationResult result = PermissionValidationResult.builder()
                    .actor("system-default")
                    .role("ROLE_ADVISOR")
                    .targetOwner(targetOwner != null ? targetOwner : "ALL")
                    .allowed(true)
                    .reason("Default backward-compatible context permitted")
                    .build();
            recordAudit(result, intent, "PORTFOLIO_QUERY");
            return result;
        }

        ResolvedActor actor = resolveActor(actorUsername.trim(), actorRole);
        boolean isPrivileged = "ROLE_ADMIN".equalsIgnoreCase(actor.role())
                || "ROLE_ADVISOR".equalsIgnoreCase(actor.role());

        boolean allowed;
        String reason;
        if (isPrivileged) {
            allowed = true;
            reason = "Authorized by role " + actor.role();
        } else if (targetOwner == null || targetOwner.isBlank()) {
            allowed = false;
            reason = "Standard user " + actor.username() + " must scope queries to their own portfolio.";
        } else {
            allowed = actor.accessibleOwners().stream()
                    .anyMatch(o -> o.equalsIgnoreCase(targetOwner.trim()));
            reason = allowed
                    ? "Owner match verified for user " + actor.username()
                    : "User " + actor.username() + " is not authorized to access portfolio owned by " + targetOwner;
        }

        PermissionValidationResult result = PermissionValidationResult.builder()
                .actor(actor.username())
                .role(actor.role())
                .targetOwner(targetOwner)
                .allowed(allowed)
                .reason(reason)
                .build();

        recordAudit(result, intent, "PORTFOLIO_QUERY");

        if (!allowed) {
            throw new UnauthorizedAccessException(reason);
        }
        return result;
    }

    private ResolvedActor resolveActor(String username, String suppliedRole) {
        if (userRepository != null) {
            try {
                Optional<WealthUser> userOpt = userRepository.findByUsernameIgnoreCase(username);
                if (userOpt.isPresent()) {
                    WealthUser user = userOpt.get();
                    return new ResolvedActor(user.getUsername(), user.getRole(),
                            user.getAccessibleOwners() != null ? user.getAccessibleOwners() : List.of());
                }
            } catch (Exception ex) {
                log.debug("MongoDB user lookup unavailable; falling back to default actor resolution: {}", ex.getMessage());
            }
        }

        String normalized = username.toLowerCase(Locale.ROOT);
        if ("advisor".equals(normalized) || "admin".equals(normalized)) {
            String role = "admin".equals(normalized) ? "ROLE_ADMIN" : "ROLE_ADVISOR";
            return new ResolvedActor(username, suppliedRole != null ? suppliedRole : role, List.of());
        }
        List<String> owners = DEFAULT_ROLE_OWNERS.getOrDefault(normalized, List.of(username));
        return new ResolvedActor(username, suppliedRole != null ? suppliedRole : "ROLE_USER", owners);
    }

    private void recordAudit(PermissionValidationResult result, PortfolioIntent intent, String action) {
        if (auditLogRepository == null) {
            return;
        }
        try {
            auditLogRepository.save(AuditLogDocument.builder()
                    .timestamp(Instant.now())
                    .actor(result.getActor())
                    .role(result.getRole())
                    .action(action)
                    .intent(intent != null ? intent.name() : "UNKNOWN")
                    .resourceOwner(result.getTargetOwner())
                    .allowed(result.isAllowed())
                    .details(result.getReason())
                    .build());
        } catch (Exception ex) {
            log.debug("Skipping audit persistence because MongoDB is unavailable: {}", ex.getMessage());
        }
    }

    private record ResolvedActor(String username, String role, List<String> accessibleOwners) {
    }
}
