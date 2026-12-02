package com.nullaccess.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlayerNamesTest {

    @Test
    void trimsAndCollapsesWhitespace() {
        assertThat(PlayerNames.normalize("   NIGHT    SHIFT  ")).isEqualTo("NIGHT SHIFT");
    }

    @Test
    void stripsControlCharacters() {
        assertThat(PlayerNames.normalize("WIRE\u0000TAP\u0007")).isEqualTo("WIRETAP");
    }

    @Test
    void neutralisesMarkupCharacters() {
        String cleaned = PlayerNames.normalize("<b>HOST</b>");

        assertThat(cleaned).doesNotContain("<").doesNotContain(">");
        assertThat(PlayerNames.validate("<b>HOST</b>")).isNull();
    }

    @Test
    void acceptsUnicodeLetters() {
        assertThat(PlayerNames.validate("Zoë")).isNull();
        assertThat(PlayerNames.validate("ÉLODIE 7")).isNull();
    }

    @Test
    void rejectsTooShortNames() {
        assertThat(PlayerNames.validate("")).isNotNull();
        assertThat(PlayerNames.validate("A")).isNotNull();
        assertThat(PlayerNames.validate("   ")).isNotNull();
        assertThat(PlayerNames.validate(null)).isNotNull();
    }

    @Test
    void rejectsTooLongNames() {
        assertThat(PlayerNames.validate("A".repeat(21))).isNotNull();
        assertThat(PlayerNames.validate("A".repeat(20))).isNull();
    }

    @Test
    void rejectsSymbolsOutsideTheAllowedSet() {
        assertThat(PlayerNames.validate("HOST@HOME")).isNotNull();
        assertThat(PlayerNames.validate("DROP;TABLE")).isNotNull();
        assertThat(PlayerNames.validate("A+B")).isNotNull();
    }

    @Test
    void acceptsDotsUnderscoresAndHyphens() {
        assertThat(PlayerNames.validate("unit.7_alpha-9")).isNull();
    }
}
