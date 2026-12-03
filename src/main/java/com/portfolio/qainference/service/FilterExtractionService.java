package com.portfolio.qainference.service;

import com.portfolio.qainference.dto.pipeline.ExtractedFilters;
import com.portfolio.qainference.dto.pipeline.ExtractedItem;
import com.portfolio.qainference.dto.pipeline.PurchaseDateFilter;
import org.springframework.stereotype.Service;

import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stage 4 (Figure 7.4): Extracts structured Purchase Date and Owner filters.
 */
@Service
public class FilterExtractionService {

    private static final Pattern BETWEEN_DATES = Pattern.compile(
            "\\b(?:between|from)\\s+(\\d{4}-\\d{2}-\\d{2})\\s+(?:and|to)\\s+(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern AFTER_ISO_DATE = Pattern.compile(
            "\\b(?:after|since|from)\\s+(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern BEFORE_ISO_DATE = Pattern.compile(
            "\\b(?:before|until|prior to)\\s+(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern ON_ISO_DATE = Pattern.compile(
            "\\b(?:on)\\s+(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final Pattern MONTH_YEAR_AFTER = Pattern.compile(
            "\\b(after|since|from|before|until|in)\\s+"
                    + "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|"
                    + "jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
                    + "\\s+(\\d{4})\\b");
    private static final Pattern YEAR_FILTER = Pattern.compile(
            "\\b(after|since|before|in)\\s+(\\d{4})\\b");

    private static final Pattern OWNER_PREPOSITION = Pattern.compile(
            "\\b(?:owned by|owner\\s*[:=]?|held by|belonging to|for owner|for client|portfolio of|for)\\s+"
                    + "([A-Za-z][a-z]+(?:\\s+[A-Za-z][a-z]+)?)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern OWNER_POSSESSIVE = Pattern.compile(
            "\\b([A-Z][a-z]+(?:\\s+[A-Z][a-z]+)?)'s\\b");

    private static final Set<String> NON_OWNER_WORDS = Set.of(
            "large", "mid", "small", "mega", "micro", "equity", "equities", "stock", "stocks",
            "bond", "bonds", "fixed", "etf", "etfs", "cash", "commodity", "mutual", "portfolio",
            "all", "my", "the", "this", "asset", "assets", "holdings", "value", "risk",
            "what", "who", "how", "it", "that", "after", "before", "since", "between"
    );

    /**
     * Extracts Purchase Date and Owner filters using both original and normalized query forms.
     */
    public ExtractedFilters extract(String originalQuery, String normalizedQuery) {
        String norm = normalizedQuery == null ? "" : normalizedQuery;
        String orig = originalQuery == null ? norm : originalQuery;

        List<ExtractedItem> items = new ArrayList<>();
        PurchaseDateFilter dateFilter = extractPurchaseDate(norm);
        if (dateFilter != null) {
            items.add(ExtractedItem.builder()
                    .name("Purchase Date")
                    .value(formatDateDisplay(dateFilter))
                    .rawMatch(dateFilter.getRawExpression())
                    .build());
        }

        String owner = extractOwner(orig);
        if (owner != null) {
            items.add(ExtractedItem.builder()
                    .name("Owner")
                    .value(owner)
                    .rawMatch(owner)
                    .build());
        }

        return ExtractedFilters.builder()
                .purchaseDate(dateFilter)
                .owner(owner)
                .filters(items)
                .build();
    }

    private PurchaseDateFilter extractPurchaseDate(String normalizedQuery) {
        Matcher between = BETWEEN_DATES.matcher(normalizedQuery);
        if (between.find()) {
            return PurchaseDateFilter.builder()
                    .operator("BETWEEN")
                    .fromDate(between.group(1))
                    .toDate(between.group(2))
                    .rawExpression(between.group(0))
                    .build();
        }

        Matcher afterIso = AFTER_ISO_DATE.matcher(normalizedQuery);
        if (afterIso.find()) {
            return PurchaseDateFilter.builder()
                    .operator("AFTER")
                    .fromDate(afterIso.group(1))
                    .rawExpression(afterIso.group(0))
                    .build();
        }

        Matcher beforeIso = BEFORE_ISO_DATE.matcher(normalizedQuery);
        if (beforeIso.find()) {
            return PurchaseDateFilter.builder()
                    .operator("BEFORE")
                    .toDate(beforeIso.group(1))
                    .rawExpression(beforeIso.group(0))
                    .build();
        }

        Matcher onIso = ON_ISO_DATE.matcher(normalizedQuery);
        if (onIso.find()) {
            return PurchaseDateFilter.builder()
                    .operator("ON")
                    .fromDate(onIso.group(1))
                    .toDate(onIso.group(1))
                    .rawExpression(onIso.group(0))
                    .build();
        }

        Matcher monthYear = MONTH_YEAR_AFTER.matcher(normalizedQuery);
        if (monthYear.find()) {
            String prep = monthYear.group(1);
            Month month = parseMonth(monthYear.group(2));
            int year = Integer.parseInt(monthYear.group(3));
            YearMonth ym = YearMonth.of(year, month);
            return buildOperatorFilter(prep, ym.atDay(1).toString(), ym.atEndOfMonth().toString(), monthYear.group(0));
        }

        Matcher yearOnly = YEAR_FILTER.matcher(normalizedQuery);
        if (yearOnly.find()) {
            String prep = yearOnly.group(1);
            int year = Integer.parseInt(yearOnly.group(2));
            return buildOperatorFilter(prep, year + "-01-01", year + "-12-31", yearOnly.group(0));
        }

        return null;
    }

    private PurchaseDateFilter buildOperatorFilter(String prep, String startDate, String endDate, String raw) {
        if ("before".equals(prep) || "until".equals(prep)) {
            return PurchaseDateFilter.builder()
                    .operator("BEFORE")
                    .toDate(startDate)
                    .rawExpression(raw)
                    .build();
        }
        if ("in".equals(prep)) {
            return PurchaseDateFilter.builder()
                    .operator("BETWEEN")
                    .fromDate(startDate)
                    .toDate(endDate)
                    .rawExpression(raw)
                    .build();
        }
        return PurchaseDateFilter.builder()
                .operator("AFTER")
                .fromDate(startDate)
                .rawExpression(raw)
                .build();
    }

    private String extractOwner(String originalQuery) {
        Matcher prepMatcher = OWNER_PREPOSITION.matcher(originalQuery);
        while (prepMatcher.find()) {
            String candidate = trimTrailingStopWords(prepMatcher.group(1).trim());
            if (isValidOwnerCandidate(candidate)) {
                return capitalizeWords(candidate);
            }
        }

        Matcher possMatcher = OWNER_POSSESSIVE.matcher(originalQuery.replace('’', '\''));
        while (possMatcher.find()) {
            String candidate = possMatcher.group(1).trim();
            if (isValidOwnerCandidate(candidate)) {
                return capitalizeWords(candidate);
            }
        }

        return null;
    }

    private String trimTrailingStopWords(String candidate) {
        String[] parts = candidate.split("\\s+");
        if (parts.length == 2 && NON_OWNER_WORDS.contains(parts[1].toLowerCase(Locale.ROOT))) {
            return parts[0];
        }
        return candidate;
    }

    private boolean isValidOwnerCandidate(String candidate) {
        if (candidate.isBlank()) {
            return false;
        }
        String firstWord = candidate.split("\\s+")[0].toLowerCase(Locale.ROOT);
        return !NON_OWNER_WORDS.contains(firstWord);
    }

    private Month parseMonth(String token) {
        return switch (token.substring(0, 3).toLowerCase(Locale.ROOT)) {
            case "jan" -> Month.JANUARY;
            case "feb" -> Month.FEBRUARY;
            case "mar" -> Month.MARCH;
            case "apr" -> Month.APRIL;
            case "may" -> Month.MAY;
            case "jun" -> Month.JUNE;
            case "jul" -> Month.JULY;
            case "aug" -> Month.AUGUST;
            case "sep" -> Month.SEPTEMBER;
            case "oct" -> Month.OCTOBER;
            case "nov" -> Month.NOVEMBER;
            case "dec" -> Month.DECEMBER;
            default -> throw new IllegalArgumentException("Unsupported month: " + token);
        };
    }

    private String capitalizeWords(String input) {
        String[] parts = input.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String part = parts[i];
            sb.append(Character.toUpperCase(part.charAt(0)))
                    .append(part.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }

    private String formatDateDisplay(PurchaseDateFilter filter) {
        return switch (filter.getOperator()) {
            case "BETWEEN" -> filter.getFromDate() + " to " + filter.getToDate();
            case "BEFORE" -> "Before " + filter.getToDate();
            case "ON" -> "On " + filter.getFromDate();
            default -> "After " + filter.getFromDate();
        };
    }
}
