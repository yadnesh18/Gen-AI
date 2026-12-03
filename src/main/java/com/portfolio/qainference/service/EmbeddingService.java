package com.portfolio.qainference.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generates normalized dense vector embeddings for document chunks and queries.
 * Uses Spring AI's {@link EmbeddingModel} if configured, otherwise falls back to
 * a deterministic 256-dimensional hashed unigram/bigram embedding so RAG works
 * seamlessly with Groq-only setups and offline tests.
 */
@Service
public class EmbeddingService {

    private static final int VECTOR_DIMENSIONS = 256;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9]+");

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(ObjectProvider<EmbeddingModel> embeddingModelProvider) {
        this.embeddingModel = embeddingModelProvider.getIfAvailable();
    }

    /**
     * Produces an L2-normalized embedding vector for {@code text}.
     */
    public double[] embed(String text) {
        if (text == null || text.isBlank()) {
            return new double[VECTOR_DIMENSIONS];
        }
        if (embeddingModel != null) {
            try {
                float[] raw = embeddingModel.embed(text);
                double[] converted = new double[raw.length];
                for (int i = 0; i < raw.length; i++) {
                    converted[i] = raw[i];
                }
                return normalize(converted);
            } catch (Exception ignored) {
                // Fall back to local feature hashing when external embedding model is unavailable.
            }
        }
        return hashEmbed(text);
    }

    /**
     * Computes cosine similarity between two equal-length vectors.
     */
    public double cosineSimilarity(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0.0 || normB == 0.0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * Computes lexical Jaccard-like recall of query tokens present in chunk text.
     */
    public double lexicalOverlap(String query, String chunkText) {
        Set<String> qTokens = tokenize(query);
        Set<String> cTokens = tokenize(chunkText);
        if (qTokens.isEmpty() || cTokens.isEmpty()) {
            return 0.0;
        }
        long hits = qTokens.stream().filter(cTokens::contains).count();
        return (double) hits / qTokens.size();
    }

    private double[] hashEmbed(String text) {
        double[] vec = new double[VECTOR_DIMENSIONS];
        String lower = text.toLowerCase(Locale.ROOT);
        Matcher matcher = TOKEN_PATTERN.matcher(lower);
        String prev = null;
        while (matcher.find()) {
            String token = matcher.group();
            if (token.length() < 2) {
                continue;
            }
            addFeature(vec, token, 1.0);
            if (prev != null) {
                addFeature(vec, prev + "_" + token, 1.4);
            }
            prev = token;
        }
        return normalize(vec);
    }

    private void addFeature(double[] vec, String feature, double weight) {
        int h = feature.hashCode();
        int idx = Math.floorMod(h, VECTOR_DIMENSIONS);
        double sign = ((h >>> 31) == 0) ? 1.0 : -1.0;
        vec[idx] += sign * weight;
    }

    private double[] normalize(double[] vec) {
        double sumSq = 0.0;
        for (double v : vec) {
            sumSq += v * v;
        }
        if (sumSq == 0.0) {
            return vec;
        }
        double norm = Math.sqrt(sumSq);
        for (int i = 0; i < vec.length; i++) {
            vec[i] /= norm;
        }
        return vec;
    }

    private Set<String> tokenize(String text) {
        Set<String> tokens = new HashSet<>();
        if (text == null) {
            return tokens;
        }
        Matcher m = TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (m.find()) {
            String t = m.group();
            if (t.length() >= 3) {
                tokens.add(t);
            }
        }
        return tokens;
    }
}
