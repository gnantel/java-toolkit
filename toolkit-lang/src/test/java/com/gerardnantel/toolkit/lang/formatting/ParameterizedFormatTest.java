package com.gerardnantel.toolkit.lang.formatting;

import static com.gerardnantel.toolkit.lang.formatting.ParameterizedFormat.format;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tests how {@code {}} placeholders are replaced and how odd patterns and arguments are handled. */
class ParameterizedFormatTest {
    @Test
    void replacesPlaceholdersInOrder() {
        assertThat(format("Value 1 is {} and value 2 is {}", "test", 123)).isEqualTo("Value 1 is test and value 2 is 123");
    }

    @Test
    void ignoresExtraArguments() {
        assertThat(format("no placeholders", "useless", "ignored")).isEqualTo("no placeholders");
    }

    @Test
    void leavesPlaceholdersWithoutArguments() {
        assertThat(format("{} and {}", "one")).isEqualTo("one and {}");
    }

    @Test
    void formatsNullArgumentAsNull() {
        assertThat(format("value {}", (Object) null)).isEqualTo("value null");
    }

    @Test
    void returnsNullStringForNullPattern() {
        assertThat(format(null, "hello")).isEqualTo("null");
    }

    @Test
    void returnsEmptyMessageForEmptyPattern() {
        assertThat(format("")).isEmpty();
    }
}
