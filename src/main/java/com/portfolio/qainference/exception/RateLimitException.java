package com.portfolio.qainference.exception;

/**
 * Thrown when the upstream LLM API rejects a request due to rate limiting (HTTP 429)
 * or when per-user rate limits are exceeded.
 */
public class RateLimitException extends RuntimeException {

    public RateLimitException(String message) {
        super(message);
    }

    public RateLimitException(String message, Throwable cause) {
        super(message, cause);
    }
}
