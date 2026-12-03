package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.WealthUser;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface WealthUserRepository extends MongoRepository<WealthUser, String> {
    Optional<WealthUser> findByUsernameIgnoreCase(String username);
}
