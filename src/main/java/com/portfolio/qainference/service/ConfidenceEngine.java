package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment;
import com.portfolio.qainference.dto.pipeline.ConfidenceAssessment.ConfidenceBand;
import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import org.springframework.stereotype.Service;

/**
 * Evaluates calibrated confidence and ambiguity across candidate intents.
 */
@Service
public class ConfidenceEngine {

    private static final double HIGH_CONFIDENCE_THRESHOLD = 0.75;
    private static final double MEDIUM_CONFIDENCE_THRESHOLD = 0.45;
    private static final double MIN_CLEAR_SCORE_MARGIN = 0.40;

    /**
     * Assesses whether the classified intent can be executed deterministically.
     */
    public ConfidenceAssessment assess(IntentClassificationResult intentResult) {
        if (intentResult == null || intentResult.getIntent() == PortfolioIntent.UNKNOWN) {
            return ConfidenceAssessment.builder()
                    .score(intentResult != null ? intentResult.getConfidence() : 0.0)
                    .band(ConfidenceBand.LOW)
                    .ambiguous(true)
                    .needsClarification(true)
                    .reason("Intent could not be deterministically mapped to a supported wealth operation.")
                    .build();
        }

        double score = intentResult.getConfidence();
        boolean closeRunnerUp = intentResult.getSecondaryIntent() != null
                && intentResult.getScoreMargin() < MIN_CLEAR_SCORE_MARGIN;

        ConfidenceBand band;
        if (score >= HIGH_CONFIDENCE_THRESHOLD && !closeRunnerUp) {
            band = ConfidenceBand.HIGH;
        } else if (score >= MEDIUM_CONFIDENCE_THRESHOLD) {
            band = ConfidenceBand.MEDIUM;
        } else {
            band = ConfidenceBand.LOW;
        }

        boolean needsClarification = band == ConfidenceBand.LOW || closeRunnerUp;
        String reason = closeRunnerUp
                ? String.format("Close competing intent detected (%s vs %s, margin=%.2f).",
                intentResult.getIntent(), intentResult.getSecondaryIntent(), intentResult.getScoreMargin())
                : String.format("Confidence band %s (score=%.2f).", band, score);

        return ConfidenceAssessment.builder()
                .score(score)
                .band(band)
                .ambiguous(closeRunnerUp)
                .needsClarification(needsClarification)
                .reason(reason)
                .build();
    }
}
