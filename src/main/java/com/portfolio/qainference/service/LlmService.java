package com.portfolio.qainference.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.config.AiProperties;
import com.portfolio.qainference.dto.pipeline.LlmDisambiguationResponse;
import com.portfolio.qainference.dto.pipeline.PortfolioIntent;
import com.portfolio.qainference.exception.AIServiceException;
import com.portfolio.qainference.exception.RateLimitException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Reusable Generative AI service providing system/user prompt separation,
 * structured JSON output parsing, rate-limit backoff retries, timeout bounding,
 * and prompt-injection protection.
 */
@Slf4j
@Service
public class LlmService {

    private static final String DISAMBIGUATION_SYSTEM_PROMPT = """
            You are an intent disambiguation assistant for a Wealth Management platform.
            Never invent financial figures, account balances, or stock recommendations.
            Classify the user query into one of:
            GET_PORTFOLIO_VALUE, PORTFOLIO_SUMMARY, GET_PORTFOLIO_HOLDINGS,
            GET_PORTFOLIO_PERFORMANCE, INVESTMENT_RETURNS, MUTUAL_FUND_DETAILS,
            GET_ASSET_ALLOCATION, TRANSACTION_HISTORY, GET_PORTFOLIO_RISK, UNKNOWN.
            Respond strictly with valid JSON matching:
            {"resolvedIntent":"...", "clarificationNeeded":true|false, "clarificationQuestion":"...", "explanation":"..."}
            """;

    private final ChatClient chatClient;
    private final AiProperties aiProperties;
    private final ExecutorService aiCallExecutor;
    private final ObjectMapper objectMapper;
    private final PromptSanitizer promptSanitizer;

    public LlmService(ChatClient.Builder chatClientBuilder,
                      AiProperties aiProperties,
                      ExecutorService aiCallExecutor,
                      ObjectMapper objectMapper,
                      PromptSanitizer promptSanitizer) {
        this.chatClient = chatClientBuilder.build();
        this.aiProperties = aiProperties;
        this.aiCallExecutor = aiCallExecutor;
        this.objectMapper = objectMapper;
        this.promptSanitizer = promptSanitizer;
    }

    /**
     * Generates a plain-text LLM response with system/user prompt separation.
     */
    public String generateText(String systemPrompt, String userPrompt) {
        String safeUserPrompt = promptSanitizer.sanitizeUserInput(userPrompt);
        String effectiveSystem = StringUtils.hasText(systemPrompt)
                ? systemPrompt
                : "You are a factual Wealth Management assistant. Never fabricate financial figures.";

        int maxAttempts = Math.max(1, aiProperties.getMaxRateLimitRetries() + 1);
        long backoffMs = Math.max(50L, aiProperties.getRetryBackoffMs());

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return executeSingleCall(effectiveSystem, safeUserPrompt);
            } catch (RateLimitException ex) {
                if (attempt == maxAttempts) {
                    throw ex;
                }
                log.warn("LLM rate limit encountered (attempt {}/{}). Retrying after {}ms",
                        attempt, maxAttempts, backoffMs);
                sleepQuietly(backoffMs);
                backoffMs *= 2;
            }
        }
        throw new AIServiceException("Failed to obtain response from LLM");
    }

    /**
     * Generates a structured JSON response and deserializes it into {@code targetType}.
     */
    public <T> T generateJson(String systemPrompt, String userPrompt, Class<T> targetType) {
        String raw = generateText(systemPrompt, userPrompt);
        String json = promptSanitizer.extractJsonPayload(raw);
        try {
            return objectMapper.readValue(json, targetType);
        } catch (Exception ex) {
            log.warn("Failed to parse structured JSON from LLM response: {}", ex.getMessage());
            throw new AIServiceException("LLM returned invalid structured JSON response", ex);
        }
    }

    /**
     * Assists the Intent Engine on low-confidence or ambiguous queries without inventing data.
     */
    public LlmDisambiguationResponse disambiguateQuery(String originalQuery,
                                                         PortfolioIntent candidateIntent,
                                                         String confidenceReason) {
        String userPrompt = "Query: " + originalQuery
                + "\nCandidate Intent: " + candidateIntent
                + "\nConfidence Note: " + confidenceReason;
        return generateJson(DISAMBIGUATION_SYSTEM_PROMPT, userPrompt, LlmDisambiguationResponse.class);
    }

    private String executeSingleCall(String systemPrompt, String userPrompt) {
        Callable<String> task = () -> chatClient
                .prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();

        Future<String> future = aiCallExecutor.submit(task);
        try {
            String result = future.get(aiProperties.getTimeoutSeconds(), TimeUnit.SECONDS);
            if (!StringUtils.hasText(result)) {
                throw new AIServiceException("Model returned an empty response");
            }
            return result;
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new AIServiceException("Timed out waiting for the AI model to respond", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AIServiceException("AI model call was interrupted", ex);
        } catch (AIServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            if (isRateLimitError(ex)) {
                throw new RateLimitException("LLM API rate limit exceeded. Please retry shortly.", ex);
            }
            throw new AIServiceException("Failed to generate a response from the AI model", ex);
        }
    }

    private boolean isRateLimitError(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String msg = current.getMessage();
            if (msg != null) {
                String lower = msg.toLowerCase(Locale.ROOT);
                if (lower.contains("429") || lower.contains("too many requests") || lower.contains("rate limit")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AIServiceException("Retry backoff interrupted", ex);
        }
    }
}
