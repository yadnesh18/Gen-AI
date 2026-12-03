package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.rag.DocumentCitation;
import com.portfolio.qainference.dto.rag.RagQueryResponse;
import com.portfolio.qainference.model.KnowledgeChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Retrieval-Augmented Generation service:
 * retrieves authorized knowledge chunks via vector cosine similarity + lexical overlap,
 * grounds LLM answers strictly in retrieved context, provides citations, and refuses to
 * hallucinate when relevant information is unavailable.
 */
@Slf4j
@Service
public class RagService {

    private static final double MIN_RELEVANCE_SCORE = 0.22;

    private static final String RAG_SYSTEM_PROMPT = """
            You are a Wealth Management knowledge assistant.
            Answer ONLY using the retrieved document excerpts below.
            Include inline citations like [Document Title | Chunk #].
            If the excerpts do not contain the answer, respond exactly that the required information is unavailable in the provided documents.
            Never invent financial policies, fees, or numbers.
            """;

    private final DocumentIngestionService ingestionService;
    private final EmbeddingService embeddingService;
    private final PromptSanitizer promptSanitizer;
    private final LlmService llmService;

    @Autowired
    public RagService(DocumentIngestionService ingestionService,
                      EmbeddingService embeddingService,
                      PromptSanitizer promptSanitizer,
                      @Autowired(required = false) LlmService llmService) {
        this.ingestionService = ingestionService;
        this.embeddingService = embeddingService;
        this.promptSanitizer = promptSanitizer;
        this.llmService = llmService;
    }

    /**
     * Answers {@code question} grounded strictly in documents accessible to {@code actorUsername}/{@code actorRole}.
     */
    public RagQueryResponse answerQuestion(String question,
                                           int topK,
                                           String actorUsername,
                                           String actorRole) {
        String safeQuestion = promptSanitizer.sanitizeUserInput(question);
        double[] queryVec = embeddingService.embed(safeQuestion);

        List<KnowledgeChunk> authorizedChunks = ingestionService.listAccessibleChunks(actorUsername, actorRole);
        List<ScoredChunk> ranked = authorizedChunks.stream()
                .map(chunk -> scoreChunk(safeQuestion, queryVec, chunk))
                .filter(sc -> sc.score() >= MIN_RELEVANCE_SCORE)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(Math.max(1, topK))
                .toList();

        if (ranked.isEmpty()) {
            return RagQueryResponse.builder()
                    .question(question)
                    .answer("The requested information is unavailable in your authorized financial documents.")
                    .grounded(false)
                    .informationAvailable(false)
                    .citations(List.of())
                    .build();
        }

        List<DocumentCitation> citations = ranked.stream()
                .map(sc -> DocumentCitation.builder()
                        .documentId(sc.chunk().getDocumentId())
                        .documentTitle(sc.chunk().getDocumentTitle())
                        .chunkIndex(sc.chunk().getChunkIndex())
                        .score(Math.round(sc.score() * 1000.0) / 1000.0)
                        .excerpt(sc.chunk().getContent())
                        .build())
                .toList();

        String answer = synthesizeGroundedAnswer(safeQuestion, citations);
        return RagQueryResponse.builder()
                .question(question)
                .answer(answer)
                .grounded(true)
                .informationAvailable(true)
                .citations(citations)
                .build();
    }

    private ScoredChunk scoreChunk(String query, double[] queryVec, KnowledgeChunk chunk) {
        double vectorSim = embeddingService.cosineSimilarity(queryVec, chunk.getEmbedding());
        double lexical = embeddingService.lexicalOverlap(query, chunk.getContent());
        double combined = 0.65 * vectorSim + 0.35 * lexical;
        return new ScoredChunk(chunk, combined);
    }

    private String synthesizeGroundedAnswer(String question, List<DocumentCitation> citations) {
        String contextBlock = citations.stream()
                .map(c -> String.format("[%s | Chunk %d] %s",
                        c.getDocumentTitle(), c.getChunkIndex(), c.getExcerpt()))
                .collect(Collectors.joining("\n\n"));

        if (llmService != null) {
            try {
                String prompt = "Retrieved Document Context:\n" + contextBlock + "\n\nQuestion:\n" + question;
                return llmService.generateText(RAG_SYSTEM_PROMPT, prompt);
            } catch (Exception ex) {
                log.warn("LLM unavailable for RAG synthesis; returning grounded document excerpts: {}", ex.getMessage());
            }
        }

        DocumentCitation top = citations.get(0);
        return String.format("According to [%s | Chunk %d]: %s",
                top.getDocumentTitle(), top.getChunkIndex(), top.getExcerpt());
    }

    private record ScoredChunk(KnowledgeChunk chunk, double score) {
    }
}
