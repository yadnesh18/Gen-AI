package com.portfolio.qainference.controller;

import com.portfolio.qainference.dto.agent.AgentQueryRequest;
import com.portfolio.qainference.dto.agent.AgentQueryResponse;
import com.portfolio.qainference.service.AgentOrchestrationService;
import com.portfolio.qainference.service.WealthToolRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Exposes multi-step agentic wealth orchestration and controlled tool discovery.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/agent")
@RequiredArgsConstructor
@Tag(name = "Agent Orchestration", description = "Multi-step agentic planning, controlled tool calling, and verified wealth execution")
public class AgentController {

    private final AgentOrchestrationService orchestrationService;

    @Operation(
            summary = "Execute a multi-step agentic wealth query",
            description = "Plans backend tool calls (LLM or deterministic), validates every tool and owner permission, "
                    + "computes metrics deterministically, and returns grounded AI commentary."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Agentic workflow completed"),
            @ApiResponse(responseCode = "400", description = "Invalid or unsafe query payload"),
            @ApiResponse(responseCode = "403", description = "Unauthorized portfolio access")
    })
    @PostMapping(
            value = "/query",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AgentQueryResponse> runAgentQuery(
            @Valid @RequestBody AgentQueryRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        log.info("Received agentic wealth query. actor={}, owner={}", userId, request.getOwner());
        return ResponseEntity.ok(orchestrationService.executeAgentQuery(request, userId, userRole));
    }

    @Operation(
            summary = "List whitelisted backend wealth tools",
            description = "Returns the approved tools that the Agentic Execution Planner may invoke."
    )
    @GetMapping(value = "/tools", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> listApprovedTools() {
        return ResponseEntity.ok(WealthToolRegistry.TOOL_CATALOG);
    }
}
