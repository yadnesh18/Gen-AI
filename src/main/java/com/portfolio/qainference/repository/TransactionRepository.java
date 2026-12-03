package com.portfolio.qainference.repository;

import com.portfolio.qainference.model.TransactionDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TransactionRepository extends MongoRepository<TransactionDocument, String> {
    List<TransactionDocument> findByOwnerIgnoreCaseOrderByTransactionDateDesc(String owner);
    List<TransactionDocument> findAllByOrderByTransactionDateDesc();
}
