package com.portfolio.qainference.controller;

import com.portfolio.qainference.model.ConversationDocument;
import com.portfolio.qainference.service.ConversationalMemoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Exposes user-isolated conversation session management endpoints.
 */
@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
@Tag(name = "Conversational Memory", description = "Session-based conversation history with strict user-level isolation")
public class ConversationController {

    private final ConversationalMemoryService memoryService;

    @Operation(summary = "List conversation sessions for the current user")
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ConversationDocument>> listSessions(
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return ResponseEntity.ok(memoryService.listSessions(userId));
    }

    @Operation(summary = "Retrieve a specific conversation session owned by the current user")
    @GetMapping(value = "/{sessionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ConversationDocument> getSession(
            @PathVariable String sessionId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return ResponseEntity.ok(memoryService.getSession(sessionId, userId));
    }

    @Operation(summary = "Delete a conversation session owned by the current user")
    @DeleteMapping(value = "/{sessionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> deleteSession(
            @PathVariable String sessionId,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        memoryService.deleteSession(sessionId, userId);
        return ResponseEntity.ok(Map.of("status", "DELETED", "sessionId", sessionId));
    }
}
