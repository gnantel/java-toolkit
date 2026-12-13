package com.gerardnantel.toolkit.lang.formatting;

import org.apache.logging.log4j.message.ParameterizedMessage;
import org.jspecify.annotations.Nullable;

/**
 * Formats messages with {@code {}} placeholders, the same way the toolkit's log messages are formatted, so exception and log messages read
 * alike. Formatting delegates to Log4j's {@link ParameterizedMessage}, since the toolkit logs through the Log4j2 API.
 */
public final class ParameterizedFormat {
    private ParameterizedFormat() {
    }

    /**
     * Replaces each {@code {}} in the pattern with the next argument. Arguments without a placeholder are ignored, and a {@code null}
     * pattern gives {@code "null"}.
     */
    public static String format(@Nullable String pattern, @Nullable Object... args) {
        return new ParameterizedMessage(pattern, args).getFormattedMessage();
    }
}
