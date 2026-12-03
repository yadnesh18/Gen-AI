package com.portfolio.qainference.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.portfolio.qainference.exception.ErrorResponse;
import com.portfolio.qainference.service.ApiRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/**
 * Enforces per-caller API rate limits across /api/v1/** endpoints.
 */
@Component
@ConditionalOnBean(ApiRateLimiter.class)
public class RateLimitFilter extends OncePerRequestFilter {

    private final ApiRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(ApiRateLimiter rateLimiter, ObjectMapper objectMapper) {
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri == null || !uri.startsWith("/api/v1/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String userId = request.getHeader("X-User-Id");
        String callerKey = (userId != null && !userId.isBlank()) ? "user:" + userId.trim() : "ip:" + request.getRemoteAddr();

        if (!rateLimiter.allowRequest(callerKey)) {
            ErrorResponse body = ErrorResponse.builder()
                    .timestamp(Instant.now())
                    .status(HttpStatus.TOO_MANY_REQUESTS.value())
                    .error(HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase())
                    .message("API rate limit exceeded. Please retry after a short pause.")
                    .path(request.getRequestURI())
                    .build();
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(objectMapper.writeValueAsString(body));
            return;
        }

        filterChain.doFilter(request, response);
    }
}
