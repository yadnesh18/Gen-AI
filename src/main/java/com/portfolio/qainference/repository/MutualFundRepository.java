package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.MutualFundDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface MutualFundRepository extends MongoRepository<MutualFundDocument, String> {
    List<MutualFundDocument> findByOwnerIgnoreCase(String owner);
}
