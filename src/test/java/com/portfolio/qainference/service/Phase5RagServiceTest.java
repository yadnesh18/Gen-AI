package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.rag.RagQueryResponse;
import com.portfolio.qainference.model.KnowledgeDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Phase5RagServiceTest {

    private EmbeddingService embeddingService;
    private DocumentIngestionService ingestionService;
    private LlmService mockedLlm;
    private RagService ragService;

    @BeforeEach
    void setUp() {
        embeddingService = new EmbeddingService(new EmptyProvider<>());
        ingestionService = new DocumentIngestionService(new EmptyProvider<>(), new EmptyProvider<>(), embeddingService);
        mockedLlm = mock(LlmService.class);
        ragService = new RagService(ingestionService, embeddingService, new PromptSanitizer(), mockedLlm);
    }

    @Test
    void uploadPdfDocument_extractsChunksAndAnswersWithCitations() throws Exception {
        byte[] pdfBytes = createSamplePdf("Acme Global Equity Fund charges a 0.22% expense ratio and requires a $1000 minimum investment.");
        MockMultipartFile file = new MockMultipartFile(
                "file", "acme-fund.pdf", "application/pdf", pdfBytes);

        KnowledgeDocument doc = ingestionService.ingestFile(
                file, "Acme Global Equity Fund Prospectus", "MUTUAL_FUND", "PUBLIC",
                List.of("ROLE_USER", "ROLE_ADVISOR"), "alice");

        assertThat(doc.getChunkCount()).isGreaterThanOrEqualTo(1);

        when(mockedLlm.generateText(anyString(), anyString()))
                .thenReturn("Acme Global Equity Fund has a 0.22% expense ratio [Acme Global Equity Fund Prospectus | Chunk 1].");

        RagQueryResponse response = ragService.answerQuestion(
                "What is the expense ratio for Acme Global Equity Fund?", 3, "alice", "ROLE_USER");

        assertThat(response.isGrounded()).isTrue();
        assertThat(response.isInformationAvailable()).isTrue();
        assertThat(response.getCitations()).isNotEmpty();
        assertThat(response.getCitations().get(0).getDocumentTitle()).contains("Acme Global Equity Fund");
        assertThat(response.getAnswer()).contains("0.22%");
    }

    @Test
    void queryWithNoRelevantContext_reportsInformationUnavailable() {
        RagQueryResponse response = ragService.answerQuestion(
                "What is the weather forecast for Antarctica penguins next Tuesday?", 3, "alice", "ROLE_USER");

        assertThat(response.isInformationAvailable()).isFalse();
        assertThat(response.isGrounded()).isFalse();
        assertThat(response.getCitations()).isEmpty();
        assertThat(response.getAnswer()).containsIgnoringCase("unavailable");
    }

    @Test
    void documentAccessPermissions_blockUserFromAdvisorOnlyDocument() {
        List<KnowledgeDocument> userDocs = ingestionService.listAccessibleDocuments("alice", "ROLE_USER");
        List<KnowledgeDocument> advisorDocs = ingestionService.listAccessibleDocuments("advisor", "ROLE_ADVISOR");

        assertThat(userDocs).noneMatch(d -> d.getTitle().contains("Advisor Compliance"));
        assertThat(advisorDocs).anyMatch(d -> d.getTitle().contains("Advisor Compliance"));

        RagQueryResponse userAttempt = ragService.answerQuestion(
                "What is the internal advisory fee tier for AUM above $250,000?", 3, "alice", "ROLE_USER");
        assertThat(userAttempt.getCitations())
                .noneMatch(c -> c.getDocumentTitle().contains("Advisor Compliance"));

        when(mockedLlm.generateText(anyString(), anyString()))
                .thenReturn("Advisory fee is 0.45% AUM above $250,000 [Advisor Compliance & Fee Schedule | Chunk 1].");

        RagQueryResponse advisorAttempt = ragService.answerQuestion(
                "What is the internal advisory fee tier for AUM above $250,000?", 3, "advisor", "ROLE_ADVISOR");
        assertThat(advisorAttempt.isInformationAvailable()).isTrue();
        assertThat(advisorAttempt.getCitations())
                .anyMatch(c -> c.getDocumentTitle().contains("Advisor Compliance"));
    }

    private byte[] createSamplePdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static final class EmptyProvider<T> implements ObjectProvider<T> {
        @Override
        public T getObject(Object... args) {
            throw new UnsupportedOperationException();
        }

        @Override
        public T getIfAvailable() {
            return null;
        }

        @Override
        public T getIfUnique() {
            return null;
        }

        @Override
        public T getObject() {
            throw new UnsupportedOperationException();
        }
    }
}
