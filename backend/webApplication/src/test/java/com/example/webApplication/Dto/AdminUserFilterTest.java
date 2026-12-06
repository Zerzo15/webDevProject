package com.example.webApplication.Dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;

class AdminUserFilterTest {
    @Test
    void normalizesKeywordsIndependentlyOfDefaultLocale() {
        Locale originalLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            AdminUserFilter filter = new AdminUserFilter(
                "I", null, null, null, null, null, false);

            assertThat(filter.normalizedKeyword()).isEqualTo("i");
        } finally {
            Locale.setDefault(originalLocale);
        }
    }
}
