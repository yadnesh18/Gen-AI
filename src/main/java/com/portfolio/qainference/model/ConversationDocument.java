package com.portfolio.qainference.model;

import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MongoDB document storing user-isolated conversational memory and turn context.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "conversations")
public class ConversationDocument {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ConversationTurn {
        private String role;
        private String content;
        private String resolvedQuery;
        private PortfolioIntent intent;
        private String targetOwner;
        private Map<String, String> entities;
        private Instant timestamp;
    }

    @Id
    private String id;

    @Indexed(unique = true)
    private String sessionId;

    @Indexed
    private String userId;

    private String title;
    private Instant createdAt;
    private Instant updatedAt;

    @Builder.Default
    private List<ConversationTurn> turns = new ArrayList<>();
}
