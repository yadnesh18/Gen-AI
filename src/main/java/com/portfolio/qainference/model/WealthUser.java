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
 * MongoDB document representing a platform user and their accessible portfolio owners.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "users")
public class WealthUser {

    @Id
    private String id;

    @Indexed(unique = true)
    private String username;

    private String displayName;

    /**
     * Role values: ROLE_USER, ROLE_ADVISOR, ROLE_ADMIN
     */
    private String role;

    /**
     * Portfolio owner names this user is authorized to inspect.
     */
    private List<String> accessibleOwners;
}
