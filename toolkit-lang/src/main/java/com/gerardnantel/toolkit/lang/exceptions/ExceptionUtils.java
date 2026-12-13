package com.gerardnantel.toolkit.lang.exceptions;

import static com.gerardnantel.toolkit.lang.formatting.ParameterizedFormat.format;
import static java.util.function.Predicate.not;
import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.apache.commons.lang3.exception.ExceptionUtils.getThrowableList;

import java.lang.reflect.InvocationTargetException;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.Validate;
import org.jspecify.annotations.Nullable;

/**
 * Creates and converts unchecked exceptions with {@code {}}-style messages, formatted like log messages.
 *
 * <p>
 * The last format argument may not be a {@link Throwable}: loggers treat a trailing {@code Throwable} as the cause rather than as a message
 * argument, so a call written in that habit would silently lose it. Pass the cause to an {@code as...} method instead.
 */
public final class ExceptionUtils {
    private static final String TRAILING_THROWABLE_MESSAGE = "Last argument of exception format argument list cannot be a Throwable instance";

    private ExceptionUtils() {
    }

    /**
     * Strips the wrappers that only carry another exception, {@link InvocationTargetException} and plain {@link RuntimeException}, and
     * returns the first exception that is more specific or has no cause. A cyclic chain made only of wrappers is returned as given.
     */
    public static @Nullable Throwable unwrap(@Nullable Throwable throwable) {
        return getThrowableList(throwable).stream().filter(not(ExceptionUtils::isWrapper)).findFirst().orElse(throwable);
    }

    private static boolean isWrapper(Throwable throwable) {
        if (throwable.getCause() == null) {
            return false;
        }
        return throwable instanceof InvocationTargetException || throwable.getClass() == RuntimeException.class;
    }

    /** Returns the unwrapped cause if it is already unchecked, or else wraps it in a {@link RuntimeException}. */
    public static RuntimeException asUnchecked(Throwable cause) {
        return asUnchecked(cause, null);
    }

    /**
     * Wraps the unwrapped cause in a {@link RuntimeException} with the formatted message; without a message, see
     * {@link #asUnchecked(Throwable)}.
     */
    public static RuntimeException asUnchecked(Throwable cause, @Nullable String format, @Nullable Object... args) {
        return asException(RuntimeException.class, RuntimeException::new, cause, format, args);
    }

    /** Returns the unwrapped cause if it is already an {@link IllegalStateException}, or else wraps it in one. */
    public static IllegalStateException asIllegalState(Throwable cause) {
        return asIllegalState(cause, null);
    }

    /**
     * Wraps the unwrapped cause in an {@link IllegalStateException} with the formatted message; without a message, see
     * {@link #asIllegalState(Throwable)}.
     */
    public static IllegalStateException asIllegalState(Throwable cause, @Nullable String format, @Nullable Object... args) {
        return asException(IllegalStateException.class, IllegalStateException::new, cause, format, args);
    }

    /** Returns the unwrapped cause if it is already an {@link IllegalArgumentException}, or else wraps it in one. */
    public static IllegalArgumentException asIllegalArgument(Throwable cause) {
        return asIllegalArgument(cause, null);
    }

    /**
     * Wraps the unwrapped cause in an {@link IllegalArgumentException} with the formatted message; without a message, see
     * {@link #asIllegalArgument(Throwable)}.
     */
    public static IllegalArgumentException asIllegalArgument(Throwable cause, @Nullable String format, @Nullable Object... args) {
        return asException(IllegalArgumentException.class, IllegalArgumentException::new, cause, format, args);
    }

    /**
     * Turns the unwrapped cause into an exception of the given type, created with its {@code (String message, Throwable cause)}
     * constructor, for example {@code asException(OrderException.class, OrderException::new, cause, "Order {} failed", orderId)}.
     *
     * <p>
     * With a blank or {@code null} format, a cause that already has the type is returned unchanged, and any other cause is wrapped with its
     * own description as the message, as the JDK's cause-only constructors do.
     */
    public static <T extends RuntimeException> T asException(
            Class<T> type,
            BiFunction<String, Throwable, T> constructor,
            Throwable cause,
            @Nullable String format,
            @Nullable Object... args
    ) {
        rejectTrailingThrowable(args);
        Throwable unwrappedCause = unwrap(cause);
        if (isNotBlank(format)) {
            return constructor.apply(format(format, args), unwrappedCause);
        }
        if (type.isInstance(unwrappedCause)) {
            return type.cast(unwrappedCause);
        }
        return constructor.apply(unwrappedCause.toString(), unwrappedCause);
    }

    private static void rejectTrailingThrowable(@Nullable Object @Nullable [] args) {
        Validate.isTrue(!endsWithThrowable(args), TRAILING_THROWABLE_MESSAGE);
    }

    private static boolean endsWithThrowable(@Nullable Object @Nullable [] args) {
        return ArrayUtils.isNotEmpty(args) && args[args.length - 1] instanceof Throwable;
    }

    /** Creates an {@link IllegalStateException} with the formatted message. */
    public static IllegalStateException newIllegalState(String format, @Nullable Object... args) {
        return newException(IllegalStateException::new, format, args);
    }

    /** Creates an {@link IllegalArgumentException} with the formatted message. */
    public static IllegalArgumentException newIllegalArgument(String format, @Nullable Object... args) {
        return newException(IllegalArgumentException::new, format, args);
    }

    /**
     * Creates an exception with the formatted message through its {@code (String message)} constructor, for example
     * {@code newException(OrderException::new, "Order {} not found", orderId)}.
     */
    public static <T extends RuntimeException> T newException(Function<String, T> constructor, String format, @Nullable Object... args) {
        rejectTrailingThrowable(args);
        return constructor.apply(format(format, args));
    }
}
