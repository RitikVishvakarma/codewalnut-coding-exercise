package com.codewalnut.catalog.service;

import com.codewalnut.catalog.entity.Category;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class SearchQueryValidator {

    public static final int MAX_QUERY_LENGTH = 80;
    public static final int MIN_PAGE = 0;
    public static final int MAX_PAGE = 1000;
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 100;

    public record ValidatedSearchQuery(
        String normalizedPrefix,
        Category category,
        int page,
        int size
    ) {
    }

    public ValidatedSearchQuery validate(String q, String category, int page, int size) {
        String normalizedPrefix = normalizeQuery(q);
        Category parsedCategory = parseCategory(category);
        validatePage(page);
        validateSize(size);
        return new ValidatedSearchQuery(normalizedPrefix, parsedCategory, page, size);
    }

    public String normalizeQuery(String q) {
        if (q == null) {
            return "";
        }
        String trimmed = q.trim();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchParameterException(
                "Query parameter 'q' must not exceed " + MAX_QUERY_LENGTH + " characters"
            );
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    public Category parseCategory(String category) {
        if (category == null) {
            return null;
        }
        String trimmed = category.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        for (Category value : Category.values()) {
            if (value.name().equals(trimmed)) {
                return value;
            }
        }
        throw new InvalidSearchParameterException(
            "Invalid category '" + trimmed + "'. Allowed values: TOOLS, OFFICE, ELECTRONICS"
        );
    }

    public void validatePage(int page) {
        if (page < MIN_PAGE || page > MAX_PAGE) {
            throw new InvalidSearchParameterException(
                "Parameter 'page' must be between " + MIN_PAGE + " and " + MAX_PAGE
            );
        }
    }

    public void validateSize(int size) {
        if (size < MIN_SIZE || size > MAX_SIZE) {
            throw new InvalidSearchParameterException(
                "Parameter 'size' must be between " + MIN_SIZE + " and " + MAX_SIZE
            );
        }
    }

    /**
     * Escapes all PCRE regex metacharacters so user input is matched as a literal
     * anchored prefix against {@code nameKey} while remaining index-friendly.
     */
    public String toAnchoredLiteralRegex(String normalizedPrefix) {
        if (normalizedPrefix == null || normalizedPrefix.isEmpty()) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(normalizedPrefix.length() + 8);
        escaped.append('^');
        for (int i = 0; i < normalizedPrefix.length(); i++) {
            char c = normalizedPrefix.charAt(i);
            if ("\\^$.|?*+()[]{}".indexOf(c) >= 0) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        return escaped.toString();
    }
}
