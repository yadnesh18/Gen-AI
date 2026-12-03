package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ExtractedEntities;
import com.portfolio.qainference.dto.pipeline.ExtractedItem;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stage 3 (Figure 7.3): Extracts domain entities such as Asset Class and Market Cap
 * from the normalized query.
 */
@Service
public class EntityExtractionService {

    private static final Map<String, String> ASSET_CLASS_PATTERNS = new LinkedHashMap<>();
    private static final Map<String, String> MARKET_CAP_PATTERNS = new LinkedHashMap<>();

    static {
        ASSET_CLASS_PATTERNS.put("fixed income", "Fixed Income");
        ASSET_CLASS_PATTERNS.put("mutual fund", "Mutual Fund");
        ASSET_CLASS_PATTERNS.put("real estate", "Real Estate");
        ASSET_CLASS_PATTERNS.put("money market", "Cash");
        ASSET_CLASS_PATTERNS.put("equity", "Equity");
        ASSET_CLASS_PATTERNS.put("stock", "Equity");
        ASSET_CLASS_PATTERNS.put("share", "Equity");
        ASSET_CLASS_PATTERNS.put("bond", "Fixed Income");
        ASSET_CLASS_PATTERNS.put("treasury", "Fixed Income");
        ASSET_CLASS_PATTERNS.put("etf", "ETF");
        ASSET_CLASS_PATTERNS.put("commodity", "Commodity");
        ASSET_CLASS_PATTERNS.put("gold", "Commodity");
        ASSET_CLASS_PATTERNS.put("cash", "Cash");

        MARKET_CAP_PATTERNS.put("mega cap", "Mega Cap");
        MARKET_CAP_PATTERNS.put("large cap", "Large Cap");
        MARKET_CAP_PATTERNS.put("mid cap", "Mid Cap");
        MARKET_CAP_PATTERNS.put("small cap", "Small Cap");
        MARKET_CAP_PATTERNS.put("micro cap", "Micro Cap");
    }

    /**
     * Extracts Asset Class and Market Cap entities from the normalized query.
     */
    public ExtractedEntities extract(String normalizedQuery) {
        String padded = " " + (normalizedQuery == null ? "" : normalizedQuery) + " ";
        List<ExtractedItem> items = new ArrayList<>();

        Match assetClassMatch = findFirstMatch(padded, ASSET_CLASS_PATTERNS);
        if (assetClassMatch != null) {
            items.add(ExtractedItem.builder()
                    .name("Asset Class")
                    .value(assetClassMatch.canonicalValue())
                    .rawMatch(assetClassMatch.rawMatch())
                    .build());
        }

        Match marketCapMatch = findFirstMatch(padded, MARKET_CAP_PATTERNS);
        if (marketCapMatch != null) {
            items.add(ExtractedItem.builder()
                    .name("Market Cap")
                    .value(marketCapMatch.canonicalValue())
                    .rawMatch(marketCapMatch.rawMatch())
                    .build());
        }

        return ExtractedEntities.builder()
                .assetClass(assetClassMatch != null ? assetClassMatch.canonicalValue() : null)
                .marketCap(marketCapMatch != null ? marketCapMatch.canonicalValue() : null)
                .entities(items)
                .build();
    }

    private Match findFirstMatch(String paddedText, Map<String, String> patterns) {
        for (Map.Entry<String, String> entry : patterns.entrySet()) {
            if (paddedText.contains(" " + entry.getKey() + " ")) {
                return new Match(entry.getValue(), entry.getKey());
            }
        }
        return null;
    }

    private record Match(String canonicalValue, String rawMatch) {
    }
}
