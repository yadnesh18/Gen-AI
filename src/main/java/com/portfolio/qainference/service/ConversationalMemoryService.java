package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.exception.UnauthorizedAccessException;
import com.portfolio.qainference.model.ConversationDocument;
import com.portfolio.qainference.model.ConversationDocument.ConversationTurn;
import com.portfolio.qainference.repository.ConversationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages user-isolated conversational sessions in MongoDB (with in-memory fallback),
 * enforces configurable turn limits, and resolves follow-up queries using prior context.
 */
@Slf4j
@Service
public class ConversationalMemoryService {

    public record ResolvedFollowUp(String resolvedQuery, String inheritedOwner) {
    }

    private final ConversationRepository conversationRepository;
    private final int maxTurns;
    private final Map<String, ConversationDocument> inMemorySessions = new ConcurrentHashMap<>();

    @Autowired
    public ConversationalMemoryService(ObjectProvider<ConversationRepository> repositoryProvider,
                                       @Value("${app.memory.max-turns:10}") int maxTurns) {
        this.conversationRepository = repositoryProvider.getIfAvailable();
        this.maxTurns = Math.max(1, maxTurns);
    }

    /**
     * Resolves anaphoric or elliptical follow-ups (e.g. "What about last year?", "Compare both")
     * against prior turns in the user's session.
     */
    public ResolvedFollowUp resolveFollowUpQuery(String sessionId, String userId, String rawQuery) {
        String effectiveUser = normalizeUserId(userId);
        if (sessionId == null || sessionId.isBlank()) {
            return new ResolvedFollowUp(rawQuery, null);
        }

        ConversationDocument session = getOrCreateSession(sessionId, effectiveUser, rawQuery);
        List<ConversationTurn> turns = session.getTurns();
        if (turns == null || turns.isEmpty()) {
            return new ResolvedFollowUp(rawQuery, null);
        }

        ConversationTurn lastUserTurn = findLastUserTurn(turns);
        String inheritedOwner = lastUserTurn != null ? lastUserTurn.getTargetOwner() : null;
        String lower = rawQuery.trim().toLowerCase(Locale.ROOT);

        if (isHistoricalFollowUp(lower)) {
            String ownerClause = inheritedOwner != null ? " for " + inheritedOwner : "";
            String resolved = "Show historical last year portfolio value and performance" + ownerClause;
            return new ResolvedFollowUp(resolved, inheritedOwner);
        }

        if (isComparisonFollowUp(lower)) {
            String ownerClause = inheritedOwner != null ? " for " + inheritedOwner : "";
            String topic = inferTopic(lastUserTurn);
            String resolved = "Compare current and previous year " + topic + ownerClause;
            return new ResolvedFollowUp(resolved, inheritedOwner);
        }

        if (lower.startsWith("what about ") || lower.startsWith("how about ")) {
            String suffix = rawQuery.trim().replaceFirst("(?i)^(what|how)\\s+about\\s+", "");
            String baseTopic = inferTopic(lastUserTurn);
            return new ResolvedFollowUp(baseTopic + " " + suffix, inheritedOwner);
        }

        return new ResolvedFollowUp(rawQuery, inheritedOwner);
    }

    /**
     * Appends a user query and assistant summary to the session, enforcing {@code maxTurns}.
     */
    public ConversationDocument recordInteraction(String sessionId,
                                                  String userId,
                                                  String originalQuery,
                                                  String resolvedQuery,
                                                  PortfolioIntent intent,
                                                  String targetOwner,
                                                  Map<String, String> entities,
                                                  String assistantReply) {
        String effectiveSessionId = (sessionId != null && !sessionId.isBlank())
                ? sessionId
                : "sess-" + UUID.randomUUID().toString().substring(0, 8);
        String effectiveUser = normalizeUserId(userId);

        ConversationDocument session = getOrCreateSession(effectiveSessionId, effectiveUser, originalQuery);
        List<ConversationTurn> turns = new ArrayList<>(session.getTurns());
        Instant now = Instant.now();

        turns.add(ConversationTurn.builder()
                .role("user")
                .content(originalQuery)
                .resolvedQuery(resolvedQuery)
                .intent(intent)
                .targetOwner(targetOwner)
                .entities(entities)
                .timestamp(now)
                .build());

        turns.add(ConversationTurn.builder()
                .role("assistant")
                .content(assistantReply)
                .intent(intent)
                .targetOwner(targetOwner)
                .timestamp(now)
                .build());

        int maxStoredMessages = maxTurns * 2;
        if (turns.size() > maxStoredMessages) {
            turns = new ArrayList<>(turns.subList(turns.size() - maxStoredMessages, turns.size()));
        }

        session.setTurns(turns);
        session.setUpdatedAt(now);
        saveSession(session);
        return session;
    }

    /**
     * Lists sessions belonging strictly to {@code userId}.
     */
    public List<ConversationDocument> listSessions(String userId) {
        String effectiveUser = normalizeUserId(userId);
        if (conversationRepository != null) {
            try {
                return conversationRepository.findByUserIdOrderByUpdatedAtDesc(effectiveUser);
            } catch (Exception ex) {
                log.debug("MongoDB session listing unavailable; using in-memory sessions: {}", ex.getMessage());
            }
        }
        return inMemorySessions.values().stream()
                .filter(s -> s.getUserId().equalsIgnoreCase(effectiveUser))
                .sorted(Comparator.comparing(ConversationDocument::getUpdatedAt).reversed())
                .toList();
    }

    /**
     * Retrieves a session only if it belongs to {@code userId}.
     */
    public ConversationDocument getSession(String sessionId, String userId) {
        String effectiveUser = normalizeUserId(userId);
        ConversationDocument session = findSessionById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation session not found: " + sessionId));
        enforceOwnership(session, effectiveUser);
        return session;
    }

    /**
     * Deletes a session only if it belongs to {@code userId}.
     */
    public void deleteSession(String sessionId, String userId) {
        ConversationDocument session = getSession(sessionId, userId);
        inMemorySessions.remove(session.getSessionId());
        if (conversationRepository != null) {
            try {
                conversationRepository.deleteBySessionId(session.getSessionId());
            } catch (Exception ex) {
                log.debug("MongoDB session delete failed: {}", ex.getMessage());
            }
        }
    }

    private ConversationDocument getOrCreateSession(String sessionId, String userId, String initialTitle) {
        Optional<ConversationDocument> existing = findSessionById(sessionId);
        if (existing.isPresent()) {
            ConversationDocument doc = existing.get();
            enforceOwnership(doc, userId);
            return doc;
        }
        Instant now = Instant.now();
        String title = initialTitle != null && initialTitle.length() > 60
                ? initialTitle.substring(0, 60) + "..."
                : initialTitle;
        ConversationDocument created = ConversationDocument.builder()
                .sessionId(sessionId)
                .userId(userId)
                .title(title != null ? title : "Wealth Session")
                .createdAt(now)
                .updatedAt(now)
                .turns(new ArrayList<>())
                .build();
        saveSession(created);
        return created;
    }

    private Optional<ConversationDocument> findSessionById(String sessionId) {
        if (conversationRepository != null) {
            try {
                Optional<ConversationDocument> fromDb = conversationRepository.findBySessionId(sessionId);
                if (fromDb.isPresent()) {
                    return fromDb;
                }
            } catch (Exception ex) {
                log.debug("MongoDB session lookup unavailable; using in-memory store: {}", ex.getMessage());
            }
        }
        return Optional.ofNullable(inMemorySessions.get(sessionId));
    }

    private void saveSession(ConversationDocument session) {
        inMemorySessions.put(session.getSessionId(), session);
        if (conversationRepository != null) {
            try {
                conversationRepository.save(session);
            } catch (Exception ex) {
                log.debug("MongoDB session save unavailable; stored in memory: {}", ex.getMessage());
            }
        }
    }

    private void enforceOwnership(ConversationDocument session, String userId) {
        if (!session.getUserId().equalsIgnoreCase(userId)) {
            throw new UnauthorizedAccessException(
                    "User " + userId + " is not authorized to access conversation session " + session.getSessionId());
        }
    }

    private String normalizeUserId(String userId) {
        return (userId == null || userId.isBlank()) ? "system-default" : userId.trim();
    }

    private ConversationTurn findLastUserTurn(List<ConversationTurn> turns) {
        for (int i = turns.size() - 1; i >= 0; i--) {
            if ("user".equalsIgnoreCase(turns.get(i).getRole())) {
                return turns.get(i);
            }
        }
        return null;
    }

    private boolean isHistoricalFollowUp(String lower) {
        return (lower.contains("last year") || lower.contains("previous year"))
                && !lower.contains("compare")
                && lower.split("\\s+").length <= 7;
    }

    private boolean isComparisonFollowUp(String lower) {
        return lower.contains("compare both")
                || lower.contains("compare them")
                || lower.equals("compare")
                || lower.equals("compare both.");
    }

    private String inferTopic(ConversationTurn lastUserTurn) {
        if (lastUserTurn == null || lastUserTurn.getIntent() == null) {
            return "portfolio value";
        }
        return switch (lastUserTurn.getIntent()) {
            case MUTUAL_FUND_DETAILS -> "mutual fund investments and returns";
            case GET_ASSET_ALLOCATION -> "asset allocation";
            case GET_PORTFOLIO_PERFORMANCE, INVESTMENT_RETURNS -> "portfolio performance";
            default -> "portfolio value";
        };
    }
}
