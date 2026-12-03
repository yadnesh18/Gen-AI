package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.KnowledgeDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface KnowledgeDocumentRepository extends MongoRepository<KnowledgeDocument, String> {
    Optional<KnowledgeDocument> findByDocumentId(String documentId);
}
