package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.ConversationDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends MongoRepository<ConversationDocument, String> {
    Optional<ConversationDocument> findBySessionId(String sessionId);
    List<ConversationDocument> findByUserIdOrderByUpdatedAtDesc(String userId);
    void deleteBySessionId(String sessionId);
}
