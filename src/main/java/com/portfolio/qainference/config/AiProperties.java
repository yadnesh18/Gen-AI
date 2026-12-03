package com.portfolio.qainference.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Application-specific tuning knobs for the outbound call to the hosted LLM.
 * Configured via {@code app.ai.*} in application.yml.
 */
@Configuration
@ConfigurationProperties(prefix = "app.ai")
@Data
public class AiProperties {

    /**
     * Max time (in seconds) the service will wait for a model response
     * before raising a timeout error to the caller.
     */
    private long timeoutSeconds = 30;

    /**
     * Maximum retry attempts on transient upstream rate limits (HTTP 429).
     */
    private int maxRateLimitRetries = 2;

    /**
     * Initial backoff in milliseconds when retrying after a rate limit response.
     */
    private long retryBackoffMs = 500;

    /**
     * Enables LLM-assisted disambiguation/fallback when the deterministic Intent Engine
     * returns LOW confidence or ambiguous signals.
     */
    private boolean enableLlmFallback = true;
}
