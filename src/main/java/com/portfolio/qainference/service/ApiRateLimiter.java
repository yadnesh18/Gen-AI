package com.portfolio.qainference.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window rate limiter keyed by caller identity (X-User-Id or client IP).
 */
@Service
public class ApiRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final int maxRequestsPerMinute;
    private final Map<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();

    public ApiRateLimiter(@Value("${app.security.rate-limit-per-minute:60}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
    }

    /**
     * Records a request for {@code key} and returns true if within the allowed quota.
     */
    public boolean allowRequest(String key) {
        long now = Instant.now().toEpochMilli();
        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() >= WINDOW_MILLIS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequestsPerMinute) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
