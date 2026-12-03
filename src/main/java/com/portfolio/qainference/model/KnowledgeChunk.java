package com.portfolio.qainference.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

/**
 * MongoDB chunk document storing chunk text, vector embedding, and access-control metadata.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "knowledge_chunks")
public class KnowledgeChunk {

    @Id
    private String id;

    @Indexed
    private String documentId;

    private String documentTitle;
    private int chunkIndex;
    private String content;
    private double[] embedding;
    private String owner;
    private List<String> allowedRoles;
}
