package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.HoldingDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface HoldingRepository extends MongoRepository<HoldingDocument, String> {
    List<HoldingDocument> findByOwnerIgnoreCase(String owner);
}
