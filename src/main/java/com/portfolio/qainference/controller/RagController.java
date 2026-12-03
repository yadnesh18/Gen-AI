package com.portfolio.qainference.controller;

import com.portfolio.qainference.dto.rag.DocumentUploadTextRequest;
import com.portfolio.qainference.dto.rag.RagQueryRequest;
import com.portfolio.qainference.dto.rag.RagQueryResponse;
import com.portfolio.qainference.model.KnowledgeDocument;
import com.portfolio.qainference.service.DocumentIngestionService;
import com.portfolio.qainference.service.RagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Exposes financial document ingestion, permission-filtered listing,
 * and grounded RAG question answering.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "RAG Knowledge Base", description = "Financial document upload, chunking, embeddings, and grounded Q&A with citations")
public class RagController {

    private final DocumentIngestionService ingestionService;
    private final RagService ragService;

    @Operation(summary = "Upload a PDF, TXT, or Markdown financial document")
    @PostMapping(
            value = "/documents/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<KnowledgeDocument> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "category", required = false, defaultValue = "POLICY") String category,
            @RequestParam(value = "owner", required = false) String owner,
            @RequestParam(value = "allowedRoles", required = false) List<String> allowedRoles,
            @RequestHeader(value = "X-User-Id", required = false) String userId) throws IOException {
        return ResponseEntity.ok(ingestionService.ingestFile(file, title, category, owner, allowedRoles, userId));
    }

    @Operation(summary = "Ingest a text financial knowledge document")
    @PostMapping(
            value = "/documents",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<KnowledgeDocument> ingestTextDocument(
            @Valid @RequestBody DocumentUploadTextRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return ResponseEntity.ok(ingestionService.ingestText(
                request.getTitle(),
                request.getCategory(),
                request.getContent(),
                "text/plain",
                request.getOwner(),
                request.getAllowedRoles(),
                userId));
    }

    @Operation(summary = "List financial documents accessible to the caller")
    @GetMapping(value = "/documents", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<KnowledgeDocument>> listDocuments(
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        return ResponseEntity.ok(ingestionService.listAccessibleDocuments(userId, userRole));
    }

    @Operation(summary = "Ask a question grounded in authorized financial documents")
    @PostMapping(
            value = "/rag/ask",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<RagQueryResponse> askRagQuestion(
            @Valid @RequestBody RagQueryRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Role", required = false) String userRole) {
        return ResponseEntity.ok(ragService.answerQuestion(request.getQuestion(), request.getTopK(), userId, userRole));
    }
}
