package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.IntentClassificationResult;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Stage 2 (Figure 7.2): Classifies a normalized portfolio query into a {@link PortfolioIntent}
 * using weighted domain phrase rules, also surfacing runner-up scores for {@link ConfidenceEngine}.
 */
@Service
public class IntentClassificationService {

    private record PhraseCue(String phrase, double weight) {
    }

    private record IntentRule(PortfolioIntent intent, List<PhraseCue> cues) {
    }

    private static final List<IntentRule> INTENT_RULES = List.of(
            new IntentRule(PortfolioIntent.GET_PORTFOLIO_VALUE, List.of(
                    new PhraseCue("total portfolio value", 3.0),
                    new PhraseCue("portfolio value", 2.8),
                    new PhraseCue("market value", 2.5),
                    new PhraseCue("total value", 2.4),
                    new PhraseCue("net worth", 2.4),
                    new PhraseCue("assets under management", 2.5),
                    new PhraseCue("aum", 2.2),
                    new PhraseCue("valuation", 2.0),
                    new PhraseCue("worth", 1.8),
                    new PhraseCue("value", 1.5),
                    new PhraseCue("how much", 1.4)
            )),
            new IntentRule(PortfolioIntent.PORTFOLIO_SUMMARY, List.of(
                    new PhraseCue("portfolio summary", 3.0),
                    new PhraseCue("overall summary", 2.7),
                    new PhraseCue("wealth summary", 2.7),
                    new PhraseCue("overview", 2.2),
                    new PhraseCue("summarize", 2.1),
                    new PhraseCue("summary", 2.0)
            )),
            new IntentRule(PortfolioIntent.GET_PORTFOLIO_HOLDINGS, List.of(
                    new PhraseCue("list holdings", 2.8),
                    new PhraseCue("show holdings", 2.8),
                    new PhraseCue("portfolio holdings", 2.6),
                    new PhraseCue("holdings", 2.2),
                    new PhraseCue("positions", 2.0),
                    new PhraseCue("what do i hold", 2.5),
                    new PhraseCue("which assets", 2.0),
                    new PhraseCue("list equity", 2.0),
                    new PhraseCue("show assets", 2.0)
            )),
            new IntentRule(PortfolioIntent.MUTUAL_FUND_DETAILS, List.of(
                    new PhraseCue("mutual fund details", 3.2),
                    new PhraseCue("mutual funds", 2.9),
                    new PhraseCue("mutual fund", 2.8),
                    new PhraseCue("expense ratio", 2.6),
                    new PhraseCue("nav", 2.2),
                    new PhraseCue("sip", 2.1),
                    new PhraseCue("funds", 1.9)
            )),
            new IntentRule(PortfolioIntent.TRANSACTION_HISTORY, List.of(
                    new PhraseCue("transaction history", 3.2),
                    new PhraseCue("recent transactions", 2.9),
                    new PhraseCue("transactions", 2.6),
                    new PhraseCue("trade history", 2.6),
                    new PhraseCue("trades", 2.1),
                    new PhraseCue("buys and sells", 2.4),
                    new PhraseCue("dividends", 2.0)
            )),
            new IntentRule(PortfolioIntent.GET_PORTFOLIO_PERFORMANCE, List.of(
                    new PhraseCue("portfolio performance", 2.8),
                    new PhraseCue("unrealized gain", 2.6),
                    new PhraseCue("annual return", 2.6),
                    new PhraseCue("performance", 2.3),
                    new PhraseCue("cagr", 2.5),
                    new PhraseCue("returns", 2.2),
                    new PhraseCue("return", 2.0),
                    new PhraseCue("profit", 1.9),
                    new PhraseCue("gain", 1.9),
                    new PhraseCue("roi", 2.2),
                    new PhraseCue("yield", 1.8)
            )),
            new IntentRule(PortfolioIntent.INVESTMENT_RETURNS, List.of(
                    new PhraseCue("investment returns", 3.1),
                    new PhraseCue("capital gains", 2.6),
                    new PhraseCue("total return", 2.5)
            )),
            new IntentRule(PortfolioIntent.GET_ASSET_ALLOCATION, List.of(
                    new PhraseCue("asset allocation", 3.0),
                    new PhraseCue("allocation", 2.4),
                    new PhraseCue("breakdown", 2.2),
                    new PhraseCue("distribution", 2.1),
                    new PhraseCue("split", 1.9),
                    new PhraseCue("weights", 2.0),
                    new PhraseCue("weight", 1.8),
                    new PhraseCue("diversification", 2.2)
            )),
            new IntentRule(PortfolioIntent.GET_PORTFOLIO_RISK, List.of(
                    new PhraseCue("portfolio risk", 2.8),
                    new PhraseCue("sharpe ratio", 2.6),
                    new PhraseCue("volatility", 2.5),
                    new PhraseCue("drawdown", 2.4),
                    new PhraseCue("risk", 2.1),
                    new PhraseCue("beta", 2.0)
            ))
    );

    /**
     * Classifies the normalized query and reports confidence, matched cues, and runner-up margin.
     */
    public IntentClassificationResult classify(String normalizedQuery) {
        if (normalizedQuery == null || normalizedQuery.isBlank()) {
            return IntentClassificationResult.builder()
                    .intent(PortfolioIntent.UNKNOWN)
                    .confidence(0.0)
                    .matchedKeywords(List.of())
                    .rationale("Query was empty after normalization")
                    .scoreMargin(0.0)
                    .build();
        }

        List<ScoredMatch> candidates = new ArrayList<>();
        for (IntentRule rule : INTENT_RULES) {
            double score = 0.0;
            List<String> matched = new ArrayList<>();
            for (PhraseCue cue : rule.cues()) {
                if (containsPhrase(normalizedQuery, cue.phrase())
                        && matched.stream().noneMatch(existing -> existing.contains(cue.phrase()))) {
                    score += cue.weight();
                    matched.add(cue.phrase());
                }
            }
            if (score > 0.0) {
                candidates.add(new ScoredMatch(rule.intent(), score, matched));
            }
        }

        if (candidates.isEmpty()) {
            return IntentClassificationResult.builder()
                    .intent(PortfolioIntent.UNKNOWN)
                    .confidence(0.25)
                    .matchedKeywords(List.of())
                    .rationale("No portfolio intent cues matched")
                    .scoreMargin(0.0)
                    .build();
        }

        candidates.sort(Comparator.comparingDouble(ScoredMatch::score).reversed());
        ScoredMatch best = candidates.get(0);
        ScoredMatch runnerUp = candidates.size() > 1 ? candidates.get(1) : null;
        double margin = runnerUp != null ? Math.round((best.score() - runnerUp.score()) * 100.0) / 100.0 : best.score();
        double confidence = Math.min(0.99, Math.round((0.68 + best.score() * 0.08) * 100.0) / 100.0);

        return IntentClassificationResult.builder()
                .intent(best.intent())
                .confidence(confidence)
                .matchedKeywords(best.matchedKeywords())
                .rationale("Matched cue(s): " + String.join(", ", best.matchedKeywords()))
                .secondaryIntent(runnerUp != null ? runnerUp.intent() : null)
                .scoreMargin(margin)
                .build();
    }

    private boolean containsPhrase(String text, String phrase) {
        String paddedText = " " + text + " ";
        return paddedText.contains(" " + phrase + " ");
    }

    private record ScoredMatch(PortfolioIntent intent, double score, List<String> matchedKeywords) {
    }
}
