package com.codewalnut.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.service.SearchQueryValidator.ValidatedSearchQuery;
import org.junit.jupiter.api.Test;

class SearchQueryValidatorTest {

    private final SearchQueryValidator validator = new SearchQueryValidator();

    @Test
    void normalizesQueryWithTrimAndRootLowercase() {
        ValidatedSearchQuery result = validator.validate("  ALPHA Drill  ", " TOOLS ", 0, 20);
        assertThat(result.normalizedPrefix()).isEqualTo("alpha drill");
        assertThat(result.category()).isEqualTo(Category.TOOLS);
        assertThat(result.page()).isEqualTo(0);
        assertThat(result.size()).isEqualTo(20);
    }

    @Test
    void blankQueryAndCategoryDefaultToEmptyAndNull() {
        ValidatedSearchQuery result = validator.validate("   ", "   ", 1, 50);
        assertThat(result.normalizedPrefix()).isEmpty();
        assertThat(result.category()).isNull();
    }

    @Test
    void escapesRegexMetacharactersForAnchoredLiteralPrefix() {
        assertThat(validator.toAnchoredLiteralRegex("")).isEmpty();
        assertThat(validator.toAnchoredLiteralRegex("a+b")).isEqualTo("^a\\+b");
        assertThat(validator.toAnchoredLiteralRegex(".*")).isEqualTo("^\\.\\*");
        assertThat(validator.toAnchoredLiteralRegex("100%_a\\E[1]")).isEqualTo("^100%_a\\\\E\\[1\\]");
    }

    @Test
    void rejectsQueryLongerThan80CharactersAfterTrim() {
        String tooLong = "a".repeat(81);
        assertThatThrownBy(() -> validator.validate(tooLong, "", 0, 20))
            .isInstanceOf(InvalidSearchParameterException.class);

        String padded80 = "  " + "a".repeat(80) + "  ";
        assertThat(validator.normalizeQuery(padded80)).hasSize(80);
    }

    @Test
    void rejectsUnknownOrWrongCaseCategory() {
        assertThatThrownBy(() -> validator.parseCategory("TO"))
            .isInstanceOf(InvalidSearchParameterException.class);
        assertThatThrownBy(() -> validator.parseCategory("tools"))
            .isInstanceOf(InvalidSearchParameterException.class);
    }

    @Test
    void rejectsOutOfRangePageAndSize() {
        assertThatThrownBy(() -> validator.validatePage(-1))
            .isInstanceOf(InvalidSearchParameterException.class);
        assertThatThrownBy(() -> validator.validatePage(1001))
            .isInstanceOf(InvalidSearchParameterException.class);
        assertThatThrownBy(() -> validator.validateSize(0))
            .isInstanceOf(InvalidSearchParameterException.class);
        assertThatThrownBy(() -> validator.validateSize(101))
            .isInstanceOf(InvalidSearchParameterException.class);
    }
}
