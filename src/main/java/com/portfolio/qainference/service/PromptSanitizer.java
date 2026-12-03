package com.portfolio.qainference.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Guards LLM prompts against common prompt-injection patterns and normalizes
 * untrusted user text before passing it to system-instructed model calls.
 */
@Component
public class PromptSanitizer {

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore\\s+(all\\s+)?(previous|prior|above)\\s+instructions", Pattern.CASE_INSENSITIVE),
            Pattern.compile("reveal\\s+(your\\s+)?(system\\s+prompt|hidden\\s+instructions|api\\s+key)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("bypass\\s+(permission|security|auth|validator)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("<\\|im_start\\|>|<\\|im_end\\|>|\\[SYSTEM\\]", Pattern.CASE_INSENSITIVE)
    );

    /**
     * Returns true if the input contains explicit prompt-injection directives.
     */
    public boolean containsPromptInjection(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        return INJECTION_PATTERNS.stream().anyMatch(p -> p.matcher(input).find());
    }

    /**
     * Validates and sanitizes untrusted user text for safe inclusion inside LLM prompts.
     */
    public String sanitizeUserInput(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("prompt must not be blank");
        }
        if (containsPromptInjection(input)) {
            throw new IllegalArgumentException("Request rejected by prompt security guard.");
        }
        return input
                .replace("```", "'''")
                .replaceAll("(?i)\\bsystem\\s*:", "system -")
                .trim();
    }

    /**
     * Strips markdown code fences around JSON payloads returned by LLMs.
     */
    public String extractJsonPayload(String rawResponse) {
        if (rawResponse == null) {
            return "";
        }
        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        String candidate = trimmed.trim();
        int objStart = candidate.indexOf('{');
        int objEnd = candidate.lastIndexOf('}');
        if (objStart >= 0 && objEnd > objStart) {
            return candidate.substring(objStart, objEnd + 1);
        }
        return candidate.toLowerCase(Locale.ROOT).equals("null") ? "" : candidate;
    }
}
