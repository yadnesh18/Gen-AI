package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.PortfolioSnapshotDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PortfolioSnapshotRepository extends MongoRepository<PortfolioSnapshotDocument, String> {
    List<PortfolioSnapshotDocument> findByOwnerIgnoreCaseOrderByYearDesc(String owner);
}
