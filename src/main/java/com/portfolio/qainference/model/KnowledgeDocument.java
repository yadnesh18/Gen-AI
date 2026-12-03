package com.portfolio.qainference.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * MongoDB metadata document for an uploaded or seeded financial knowledge document.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "knowledge_documents")
public class KnowledgeDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String documentId;

    private String title;
    private String category;
    private String contentType;
    private String owner;
    private List<String> allowedRoles;
    private int chunkCount;
    private String uploadedBy;
    private Instant uploadedAt;
}
