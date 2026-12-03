package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.ReportDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ReportRepository extends MongoRepository<ReportDocument, String> {
    Optional<ReportDocument> findByReportId(String reportId);
    List<ReportDocument> findByOwnerIgnoreCaseOrderByGeneratedAtDesc(String owner);
    List<ReportDocument> findAllByOrderByGeneratedAtDesc();
}
