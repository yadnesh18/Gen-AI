package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.KnowledgeChunk;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface KnowledgeChunkRepository extends MongoRepository<KnowledgeChunk, String> {
    List<KnowledgeChunk> findByDocumentId(String documentId);
}
