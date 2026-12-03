package com.portfolio.qainference.service;

import com.portfolio.qainference.model.KnowledgeChunk;
import com.portfolio.qainference.model.KnowledgeDocument;
import com.portfolio.qainference.repository.KnowledgeChunkRepository;
import com.portfolio.qainference.repository.KnowledgeDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Handles financial document text extraction (PDF/TXT/MD), overlapping chunking,
 * embedding generation, storage in MongoDB (with in-memory fallback), and access control.
 */
@Slf4j
@Service
public class DocumentIngestionService {

    private static final int CHUNK_SIZE_CHARS = 450;
    private static final int CHUNK_OVERLAP_CHARS = 80;

    private final KnowledgeDocumentRepository documentRepository;
    private final KnowledgeChunkRepository chunkRepository;
    private final EmbeddingService embeddingService;

    private final List<KnowledgeDocument> inMemoryDocs = new CopyOnWriteArrayList<>();
    private final List<KnowledgeChunk> inMemoryChunks = new CopyOnWriteArrayList<>();

    public DocumentIngestionService(ObjectProvider<KnowledgeDocumentRepository> docRepoProvider,
                                    ObjectProvider<KnowledgeChunkRepository> chunkRepoProvider,
                                    EmbeddingService embeddingService) {
        this.documentRepository = docRepoProvider.getIfAvailable();
        this.chunkRepository = chunkRepoProvider.getIfAvailable();
        this.embeddingService = embeddingService;
        seedDefaultKnowledgeIfEmpty();
    }

    /**
     * Ingests an uploaded multipart PDF, TXT, or Markdown file.
     */
    public KnowledgeDocument ingestFile(MultipartFile file,
                                        String title,
                                        String category,
                                        String owner,
                                        List<String> allowedRoles,
                                        String uploadedBy) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file must not be empty");
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.txt";
        String resolvedTitle = (title != null && !title.isBlank()) ? title.trim() : filename;
        String text = extractText(file.getBytes(), filename, file.getContentType());

        return ingestText(resolvedTitle, category, text, file.getContentType(), owner, allowedRoles, uploadedBy);
    }

    /**
     * Chunks, embeds, and persists raw document text with role/owner access metadata.
     */
    public KnowledgeDocument ingestText(String title,
                                        String category,
                                        String rawText,
                                        String contentType,
                                        String owner,
                                        List<String> allowedRoles,
                                        String uploadedBy) {
        if (rawText == null || rawText.isBlank()) {
            throw new IllegalArgumentException("Extracted document text is empty");
        }

        String docId = "doc-" + UUID.randomUUID().toString().substring(0, 8);
        List<String> effectiveRoles = (allowedRoles == null || allowedRoles.isEmpty())
                ? List.of("ROLE_USER", "ROLE_ADVISOR", "ROLE_ADMIN")
                : allowedRoles;
        String effectiveOwner = (owner != null && !owner.isBlank()) ? owner.trim() : "PUBLIC";

        List<String> chunksText = chunkText(rawText);
        List<KnowledgeChunk> chunks = new ArrayList<>(chunksText.size());
        for (int i = 0; i < chunksText.size(); i++) {
            String chunkContent = chunksText.get(i);
            chunks.add(KnowledgeChunk.builder()
                    .documentId(docId)
                    .documentTitle(title)
                    .chunkIndex(i + 1)
                    .content(chunkContent)
                    .embedding(embeddingService.embed(chunkContent))
                    .owner(effectiveOwner)
                    .allowedRoles(effectiveRoles)
                    .build());
        }

        KnowledgeDocument doc = KnowledgeDocument.builder()
                .documentId(docId)
                .title(title)
                .category(category != null && !category.isBlank() ? category : "POLICY")
                .contentType(contentType != null ? contentType : "text/plain")
                .owner(effectiveOwner)
                .allowedRoles(effectiveRoles)
                .chunkCount(chunks.size())
                .uploadedBy(uploadedBy != null && !uploadedBy.isBlank() ? uploadedBy : "system")
                .uploadedAt(Instant.now())
                .build();

        saveDocumentAndChunks(doc, chunks);
        return doc;
    }

    /**
     * Lists documents authorized for the requesting actor and role.
     */
    public List<KnowledgeDocument> listAccessibleDocuments(String actorUsername, String actorRole) {
        return loadAllDocuments().stream()
                .filter(d -> isAuthorized(d.getOwner(), d.getAllowedRoles(), actorUsername, actorRole))
                .toList();
    }

    /**
     * Retrieves all chunks the requesting actor and role are permitted to read.
     */
    public List<KnowledgeChunk> listAccessibleChunks(String actorUsername, String actorRole) {
        return loadAllChunks().stream()
                .filter(c -> isAuthorized(c.getOwner(), c.getAllowedRoles(), actorUsername, actorRole))
                .toList();
    }

    public boolean isAuthorized(String docOwner,
                                List<String> allowedRoles,
                                String actorUsername,
                                String actorRole) {
        if ("ROLE_ADMIN".equalsIgnoreCase(actorRole) || "ROLE_ADVISOR".equalsIgnoreCase(actorRole)) {
            return true;
        }
        boolean publicDoc = docOwner == null || docOwner.isBlank() || "PUBLIC".equalsIgnoreCase(docOwner);
        boolean ownerMatch = actorUsername != null && !actorUsername.isBlank() && docOwner != null
                && (docOwner.equalsIgnoreCase(actorUsername)
                || docOwner.replace(" ", ".").equalsIgnoreCase(actorUsername));
        if (!publicDoc && !ownerMatch) {
            return false;
        }
        if (allowedRoles == null || allowedRoles.isEmpty()) {
            return true;
        }
        String effectiveRole = (actorRole == null || actorRole.isBlank()) ? "ROLE_USER" : actorRole;
        return allowedRoles.stream().anyMatch(r -> r.equalsIgnoreCase(effectiveRole));
    }

    public List<String> chunkText(String rawText) {
        String cleaned = rawText.replaceAll("\\r\\n?", "\n").replaceAll("[ \\t]+", " ").trim();
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < cleaned.length()) {
            int end = Math.min(cleaned.length(), start + CHUNK_SIZE_CHARS);
            if (end < cleaned.length()) {
                int lastSpace = cleaned.lastIndexOf(' ', end);
                if (lastSpace > start + CHUNK_SIZE_CHARS / 2) {
                    end = lastSpace;
                }
            }
            String part = cleaned.substring(start, end).trim();
            if (!part.isEmpty()) {
                chunks.add(part);
            }
            if (end >= cleaned.length()) {
                break;
            }
            start = Math.max(end - CHUNK_OVERLAP_CHARS, start + 1);
        }
        return chunks;
    }

    private String extractText(byte[] bytes, String filename, String contentType) throws IOException {
        boolean isPdf = filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("pdf"));
        if (isPdf) {
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                return new PDFTextStripper().getText(pdf);
            }
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private void saveDocumentAndChunks(KnowledgeDocument doc, List<KnowledgeChunk> chunks) {
        inMemoryDocs.add(doc);
        inMemoryChunks.addAll(chunks);
        if (documentRepository != null && chunkRepository != null) {
            try {
                documentRepository.save(doc);
                chunkRepository.saveAll(chunks);
            } catch (Exception ex) {
                log.debug("MongoDB knowledge persistence unavailable; retained in memory: {}", ex.getMessage());
            }
        }
    }

    private List<KnowledgeDocument> loadAllDocuments() {
        if (documentRepository != null) {
            try {
                List<KnowledgeDocument> dbDocs = documentRepository.findAll();
                if (!dbDocs.isEmpty()) {
                    return dbDocs;
                }
            } catch (Exception ex) {
                log.debug("MongoDB knowledge_documents query failed; using in-memory store: {}", ex.getMessage());
            }
        }
        return inMemoryDocs;
    }

    private List<KnowledgeChunk> loadAllChunks() {
        if (chunkRepository != null) {
            try {
                List<KnowledgeChunk> dbChunks = chunkRepository.findAll();
                if (!dbChunks.isEmpty()) {
                    return dbChunks;
                }
            } catch (Exception ex) {
                log.debug("MongoDB knowledge_chunks query failed; using in-memory store: {}", ex.getMessage());
            }
        }
        return inMemoryChunks;
    }

    private void seedDefaultKnowledgeIfEmpty() {
        if (documentRepository != null) {
            try {
                if (documentRepository.count() > 0) {
                    return;
                }
            } catch (Exception ex) {
                log.debug("Skipping MongoDB knowledge count check during startup: {}", ex.getMessage());
            }
        }
        ingestText(
                "Vanguard Blue Chip Growth Fund Fact Sheet",
                "MUTUAL_FUND",
                "Vanguard Blue Chip Growth Fund (MF-LCG-01) targets large-cap U.S. growth equities with an annual expense ratio of 0.18% and a moderate-high risk rating. Systematic Investment Plans (SIP) can be started with $500 monthly.",
                "text/plain",
                "PUBLIC",
                List.of("ROLE_USER", "ROLE_ADVISOR", "ROLE_ADMIN"),
                "system-seed"
        );
        ingestText(
                "Wealth Management Investment Policy Statement",
                "POLICY",
                "Under the Wealth Management Investment Policy Statement, diversified portfolios maintain target bands of 50-70% Equity, 20-35% Fixed Income, and 5-15% Cash/Money Market reserves. Rebalancing is triggered when any asset class drifts more than 5% from target weight.",
                "text/plain",
                "PUBLIC",
                List.of("ROLE_USER", "ROLE_ADVISOR", "ROLE_ADMIN"),
                "system-seed"
        );
        ingestText(
                "Advisor Compliance & Fee Schedule",
                "POLICY",
                "Internal advisory fee tier is 0.45% AUM for balances above $250,000 and 0.65% AUM for standard accounts. Confidential compliance audit procedures apply to advisor-managed rebalancing.",
                "text/plain",
                "ADVISOR_ONLY",
                List.of("ROLE_ADVISOR", "ROLE_ADMIN"),
                "system-seed"
        );
    }
}
