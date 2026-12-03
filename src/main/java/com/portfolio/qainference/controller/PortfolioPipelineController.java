package com.portfolio.qainference.controller;

import com.portfolio.qainference.dto.pipeline.PipelineExecutionResponse;
import com.portfolio.qainference.dto.pipeline.PipelineQueryRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.dto.pipeline.VariationsEvaluationResponse;
import com.portfolio.qainference.model.MutualFundDocument;
import com.portfolio.qainference.model.TransactionDocument;
import com.portfolio.qainference.service.MutualFundService;
import com.portfolio.qainference.service.PermissionValidator;
import com.portfolio.qainference.service.PortfolioPipelineService;
import com.portfolio.qainference.service.PortfolioService;
import com.portfolio.qainference.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes the end-to-end portfolio natural-language query pipeline, direct
 * structured request execution, mutual fund/transaction wealth endpoints,
 * and ten-variation evaluation endpoints.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/portfolio")
@Tag(name = "Portfolio Pipeline", description = "NL normalization, intent/entity/filter extraction, rule/confidence/planner engines, and wealth execution")
public class PortfolioPipelineController {

    private final PortfolioPipelineService pipelineService;
    private final PortfolioService portfolioService;
    private final MutualFundService mutualFundService;
    private final TransactionService transactionService;
    private final PermissionValidator permissionValidator;

    @Autowired
    public PortfolioPipelineController(PortfolioPipelineService pipelineService,
                                       PortfolioService portfolioService,
                                       @Autowired(required = false) MutualFundService mutualFundService,
                                       @Autowired(required = false) TransactionService transactionService,
                                       @Autowired(required = false) PermissionValidator permissionValidator) {
        this.pipelineService = pipelineService;
        this.portfolioService = portfolioService;
        this.mutualFundService = mutualFundService;
        this.transactionService = transactionService;
        this.permissionValidator = permissionValidator;
    }

    @Operation(
            summary = "Run the full NL-to-portfolio execution pipeline",
            description = "Executes text normalization, intent classification, entity/filter extraction, "
                    + "confidence assessment, rule evaluation, execution planning, permission validation, and business service execution."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pipeline executed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid query payload"),
            @ApiResponse(responseCode = "403", description = "Unauthorized access to target portfolio owner")
    })
    @PostMapping(
            value = "/pipeline",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PipelineExecutionResponse> runPipeline(
            @Valid @RequestBody PipelineQueryRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        log.info("Running portfolio NL pipeline. queryLength={}, includeAiSummary={}, actor={}",
                request.getQuery().length(), request.isIncludeAiSummary(), userId);
        PipelineExecutionResponse response = userId == null
                ? pipelineService.runPipeline(request.getQuery(), request.isIncludeAiSummary())
                : pipelineService.runPipeline(request.getQuery(), request.isIncludeAiSummary(), userId, userRole);
        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Execute a structured portfolio request",
            description = "Directly executes a structured PortfolioExecutionRequest against the portfolio holdings service."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Portfolio request executed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid structured request")
    })
    @PostMapping(
            value = "/execute",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PortfolioExecutionResult> executeRequest(@Valid @RequestBody PortfolioExecutionRequest request) {
        log.info("Executing structured portfolio request. requestId={}, intent={}",
                request.getRequestId(), request.getIntent());
        return ResponseEntity.ok(portfolioService.execute(request));
    }

    @Operation(
            summary = "Evaluate ten natural-language query variations",
            description = "Runs ten canonical natural-language portfolio queries through the NLP pipeline "
                    + "and returns expected vs. predicted intent mappings."
    )
    @ApiResponse(responseCode = "200", description = "Evaluation report generated successfully")
    @GetMapping(
            value = "/variations",
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<VariationsEvaluationResponse> evaluateVariations() {
        log.info("Evaluating ten natural-language portfolio query variations");
        return ResponseEntity.ok(pipelineService.evaluateTenVariations());
    }

    @Operation(summary = "List mutual fund positions", description = "Retrieves mutual fund details optionally filtered by owner and assetClass.")
    @GetMapping(value = "/mutual-funds", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<MutualFundDocument>> listMutualFunds(
            @RequestParam(required = false) String owner,
            @RequestParam(required = false) String assetClass,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        if (permissionValidator != null) {
            permissionValidator.validate(userId, userRole, owner, PortfolioIntent.MUTUAL_FUND_DETAILS);
        }
        return ResponseEntity.ok(mutualFundService != null
                ? mutualFundService.findMutualFunds(owner, assetClass)
                : List.of());
    }

    @Operation(summary = "List transaction history", description = "Retrieves portfolio transactions optionally filtered by owner.")
    @GetMapping(value = "/transactions", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<TransactionDocument>> listTransactions(
            @RequestParam(required = false) String owner,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        if (permissionValidator != null) {
            permissionValidator.validate(userId, userRole, owner, PortfolioIntent.TRANSACTION_HISTORY);
        }
        return ResponseEntity.ok(transactionService != null
                ? transactionService.findTransactions(owner)
                : List.of());
    }
}
