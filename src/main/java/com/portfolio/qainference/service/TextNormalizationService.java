package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.NormalizationResult;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Stage 1 (Figure 7.1): Normalizes raw user queries into canonical lowercase text
 * while preserving ISO dates and possessive markers needed downstream.
 */
@Service
public class TextNormalizationService {

    private static final Map<Pattern, String> CONTRACTIONS = new LinkedHashMap<>();
    private static final Map<Pattern, String> DOMAIN_SYNONYMS = new LinkedHashMap<>();
    private static final Pattern HYPHENATED_COMPOUND = Pattern.compile("\\b([a-z]+)-([a-z]+)\\b");
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[?!.;,]+");
    private static final Pattern MULTI_WHITESPACE = Pattern.compile("\\s+");

    static {
        CONTRACTIONS.put(Pattern.compile("\\bwhat['’]s\\b"), "what is");
        CONTRACTIONS.put(Pattern.compile("\\bwho['’]s\\b"), "who is");
        CONTRACTIONS.put(Pattern.compile("\\bhow['’]s\\b"), "how is");
        CONTRACTIONS.put(Pattern.compile("\\bit['’]s\\b"), "it is");
        CONTRACTIONS.put(Pattern.compile("\\blet['’]s\\b"), "let us");
        CONTRACTIONS.put(Pattern.compile("\\bi['’]m\\b"), "i am");
        CONTRACTIONS.put(Pattern.compile("\\bdon['’]t\\b"), "do not");

        DOMAIN_SYNONYMS.put(Pattern.compile("\\bequities\\b"), "equity");
        DOMAIN_SYNONYMS.put(Pattern.compile("\\bstocks\\b"), "equity");
        DOMAIN_SYNONYMS.put(Pattern.compile("\\bbonds\\b"), "fixed income");
        DOMAIN_SYNONYMS.put(Pattern.compile("\\betfs\\b"), "etf");
        DOMAIN_SYNONYMS.put(Pattern.compile("\\ba\\.u\\.m\\.?\\b"), "aum");
    }

    /**
     * Normalizes the incoming natural-language query and records each transformation step.
     */
    public NormalizationResult normalize(String originalQuery) {
        if (originalQuery == null) {
            throw new IllegalArgumentException("query must not be null");
        }

        List<String> steps = new ArrayList<>();
        String text = originalQuery.trim();
        if (!text.equals(originalQuery)) {
            steps.add("Trimmed leading and trailing whitespace");
        }

        String lowercased = text.replace('’', '\'').toLowerCase(Locale.ROOT);
        if (!lowercased.equals(text)) {
            steps.add("Converted text to lowercase");
        }
        text = lowercased;

        String afterContractions = applyReplacements(text, CONTRACTIONS);
        if (!afterContractions.equals(text)) {
            steps.add("Expanded English contractions");
        }
        text = afterContractions;

        // Replace hyphens between alphabetic words (e.g., large-cap -> large cap) without touching ISO dates.
        String afterHyphens = HYPHENATED_COMPOUND.matcher(text).replaceAll("$1 $2");
        if (!afterHyphens.equals(text)) {
            steps.add("Normalized hyphenated terms");
        }
        text = afterHyphens;

        String afterSynonyms = applyReplacements(text, DOMAIN_SYNONYMS);
        if (!afterSynonyms.equals(text)) {
            steps.add("Canonicalized plural domain terms");
        }
        text = afterSynonyms;

        String afterPunctuation = TRAILING_PUNCTUATION.matcher(text).replaceAll(" ");
        if (!afterPunctuation.equals(text)) {
            steps.add("Removed punctuation");
        }
        text = afterPunctuation;

        String collapsed = MULTI_WHITESPACE.matcher(text).replaceAll(" ").trim();
        if (!collapsed.equals(text)) {
            steps.add("Collapsed extra whitespace");
        }

        return NormalizationResult.builder()
                .originalQuery(originalQuery)
                .normalizedQuery(collapsed)
                .appliedSteps(steps)
                .build();
    }

    private String applyReplacements(String input, Map<Pattern, String> rules) {
        String current = input;
        for (Map.Entry<Pattern, String> entry : rules.entrySet()) {
            current = entry.getKey().matcher(current).replaceAll(entry.getValue());
        }
        return current;
    }
}
