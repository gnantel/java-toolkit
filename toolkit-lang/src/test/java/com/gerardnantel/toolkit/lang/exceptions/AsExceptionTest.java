package com.gerardnantel.toolkit.lang.exceptions;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asException;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalState;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asUnchecked;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import org.junit.jupiter.api.Test;

/** Tests how the {@code as...} methods convert a cause: returned unchanged, wrapped, wrapped with a message, and unwrapped first. */
class AsExceptionTest {
    private final IOException checkedCause = new IOException("disk full");

    @Test
    void asUncheckedWrapsCheckedCause() {
        assertThat(asUnchecked(checkedCause)).isExactlyInstanceOf(RuntimeException.class)
                .hasMessage(checkedCause.toString())
                .hasCause(checkedCause);
    }

    @Test
    void asUncheckedWrapsWithMessage() {
        assertThat(asUnchecked(checkedCause, "Error {}", "doing something")).isExactlyInstanceOf(RuntimeException.class)
                .hasMessage("Error doing something")
                .hasCause(checkedCause);
    }

    @Test
    void asUncheckedReturnsUncheckedCauseUnchangedWithoutMessage() {
        IllegalStateException cause = new IllegalStateException();

        assertThat(asUnchecked(cause)).isSameAs(cause);
        assertThat(asUnchecked(cause, null)).isSameAs(cause);
        assertThat(asUnchecked(cause, "")).isSameAs(cause);
        assertThat(asUnchecked(cause, "   ")).isSameAs(cause);
    }

    @Test
    void asUncheckedWrapsUncheckedCauseWithMessage() {
        RuntimeException cause = new RuntimeException();

        assertThat(asUnchecked(cause, "Error {}", 123)).isNotSameAs(cause).hasMessage("Error 123").hasCause(cause);
    }

    @Test
    void asUncheckedUnwrapsCause() {
        InvocationTargetException wrapper = new InvocationTargetException(checkedCause);

        assertThat(asUnchecked(wrapper)).hasCause(checkedCause);
        assertThat(asUnchecked(wrapper, "Error {}", "doing something")).hasCause(checkedCause);
    }

    @Test
    void asIllegalStateWrapsCheckedCause() {
        assertThat(asIllegalState(checkedCause)).hasMessage(checkedCause.toString()).hasCause(checkedCause);
        assertThat(asIllegalState(checkedCause, "Error {}", "doing something")).hasMessage("Error doing something")
                .hasCause(checkedCause);
    }

    @Test
    void asIllegalStateReturnsIllegalStateCauseUnchangedWithoutMessage() {
        IllegalStateException cause = new IllegalStateException();

        assertThat(asIllegalState(cause)).isSameAs(cause);
        assertThat(asIllegalState(cause, "  ")).isSameAs(cause);
        assertThat(asIllegalState(cause, "Error {}", 123)).isNotSameAs(cause).hasMessage("Error 123").hasCause(cause);
    }

    @Test
    void asIllegalStateWrapsOtherUncheckedCause() {
        IllegalArgumentException cause = new IllegalArgumentException();

        assertThat(asIllegalState(cause)).isExactlyInstanceOf(IllegalStateException.class).hasCause(cause);
    }

    @Test
    void asIllegalStateUnwrapsCause() {
        assertThat(asIllegalState(new InvocationTargetException(checkedCause), "Error")).hasCause(checkedCause);
    }

    @Test
    void asIllegalArgumentWrapsCheckedCause() {
        assertThat(asIllegalArgument(checkedCause)).hasMessage(checkedCause.toString()).hasCause(checkedCause);
        assertThat(asIllegalArgument(checkedCause, "Error {}", 123)).hasMessage("Error 123").hasCause(checkedCause);
    }

    @Test
    void asIllegalArgumentReturnsIllegalArgumentCauseUnchangedWithoutMessage() {
        IllegalArgumentException cause = new IllegalArgumentException();

        assertThat(asIllegalArgument(cause)).isSameAs(cause);
        assertThat(asIllegalArgument(cause, "")).isSameAs(cause);
        assertThat(asIllegalArgument(cause, "Error {}", 123)).isNotSameAs(cause).hasMessage("Error 123").hasCause(cause);
    }

    @Test
    void asIllegalArgumentUnwrapsCause() {
        assertThat(asIllegalArgument(new InvocationTargetException(checkedCause), "Error")).hasCause(checkedCause);
    }

    @Test
    void asExceptionCreatesCustomTypeThroughConstructorReference() {
        assertThat(asException(OrderException.class, OrderException::new, checkedCause, "Order {} failed", 42))
                .isExactlyInstanceOf(OrderException.class)
                .hasMessage("Order 42 failed")
                .hasCause(checkedCause);
    }

    @Test
    void asExceptionReturnsCustomTypeCauseUnchangedWithoutMessage() {
        OrderException cause = new OrderException("failed", checkedCause);

        assertThat(asException(OrderException.class, OrderException::new, cause, null)).isSameAs(cause);
    }

    @Test
    void asExceptionRejectsTrailingThrowableArgument() {
        assertThatIllegalArgumentException()
                .isThrownBy(
                        () -> asException(
                                IllegalStateException.class,
                                IllegalStateException::new,
                                checkedCause,
                                "Error {}",
                                123,
                                new IOException()
                        )
                )
                .withMessage("Last argument of exception format argument list cannot be a Throwable instance")
                .withNoCause();
    }

    @Test
    void rejectsTrailingThrowableArgumentWithoutMessage() {
        assertThatIllegalArgumentException().isThrownBy(() -> asIllegalState(checkedCause, "", new IOException()))
                .withMessage("Last argument of exception format argument list cannot be a Throwable instance");
    }

    /** An application exception with only a message-and-cause constructor. */
    private static final class OrderException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        OrderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
