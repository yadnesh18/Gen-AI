package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioExecutionRequest;
import com.portfolio.qainference.dto.pipeline.PurchaseDateFilter;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stage 5 (Figure 7.5): Builds a structured JSON execution request from classified intent,
 * extracted entities, and extracted filters.
 */
@Service
public class StructuredRequestBuilderService {

    /**
     * Assembles a strongly-typed {@link PortfolioExecutionRequest}.
     */
    public PortfolioExecutionRequest buildRequest(IntentClassificationResult intentResult,
                                                   ExtractedEntities entities,
                                                   ExtractedFilters filters) {
        Map<String, String> entityMap = new LinkedHashMap<>();
        if (entities != null) {
            if (entities.getAssetClass() != null) {
                entityMap.put("assetClass", entities.getAssetClass());
            }
            if (entities.getMarketCap() != null) {
                entityMap.put("marketCap", entities.getMarketCap());
            }
        }

        Map<String, Object> filterMap = new LinkedHashMap<>();
        if (filters != null) {
            PurchaseDateFilter dateFilter = filters.getPurchaseDate();
            if (dateFilter != null) {
                Map<String, String> dateConstraint = new LinkedHashMap<>();
                dateConstraint.put("operator", dateFilter.getOperator());
                if (dateFilter.getFromDate() != null) {
                    dateConstraint.put("from", dateFilter.getFromDate());
                }
                if (dateFilter.getToDate() != null) {
                    dateConstraint.put("to", dateFilter.getToDate());
                }
                filterMap.put("purchaseDate", dateConstraint);
            }
            if (filters.getOwner() != null) {
                filterMap.put("owner", filters.getOwner());
            }
        }

        String shortId = UUID.randomUUID().toString().substring(0, 8);
        return PortfolioExecutionRequest.builder()
                .requestId("req-" + shortId)
                .intent(intentResult.getIntent())
                .entities(entityMap)
                .filters(filterMap)
                .currency("USD")
                .includeBreakdown(true)
                .build();
    }
}
