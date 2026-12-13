package com.gerardnantel.toolkit.lang.exceptions;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newException;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalState;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** Tests that the {@code new...} methods create exceptions with formatted messages and reject a trailing {@code Throwable}. */
class NewExceptionTest {
    @Test
    void newIllegalStateFormatsMessageWithoutCause() {
        assertThat(newIllegalState("Error {}", 123)).isExactlyInstanceOf(IllegalStateException.class)
                .hasMessage("Error 123")
                .hasNoCause();
    }

    @Test
    void newIllegalArgumentFormatsMessageWithoutCause() {
        assertThat(newIllegalArgument("Error {}", 123)).isExactlyInstanceOf(IllegalArgumentException.class)
                .hasMessage("Error 123")
                .hasNoCause();
    }

    @Test
    void newExceptionCreatesCustomTypeThroughConstructorReference() {
        assertThat(newException(OrderNotFoundException::new, "Order {} not found", 42)).isExactlyInstanceOf(OrderNotFoundException.class)
                .hasMessage("Order 42 not found")
                .hasNoCause();
    }

    @Test
    void newExceptionRejectsTrailingThrowableArgument() {
        assertThatIllegalArgumentException().isThrownBy(() -> newIllegalState("Error {}", 123, new IOException()))
                .withMessage("Last argument of exception format argument list cannot be a Throwable instance")
                .withNoCause();
    }

    @Test
    void acceptsThrowableBeforeLastArgument() {
        assertThat(newIllegalState("{} while {}", new IOException("disk full"), "saving"))
                .hasMessage("java.io.IOException: disk full while saving");
    }

    /** An application exception with only a message constructor. */
    private static final class OrderNotFoundException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        OrderNotFoundException(String message) {
            super(message);
        }
    }
}
