package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

/** Reads the value of one telemetry tag from a method call. Safe for use by concurrent calls. */
public final class TagReader {
    private static final Logger LOGGER = LogManager.getLogger(TagReader.class);

    private final String key;
    private final boolean readAfterCall;
    private final MethodHandle valueHandle;
    private final Method method;
    private final AtomicBoolean hasWarned = new AtomicBoolean();

    TagReader(String key, boolean readAfterCall, MethodHandle valueHandle, Method method) {
        this.key = key;
        this.readAfterCall = readAfterCall;
        this.valueHandle = valueHandle;
        this.method = method;
    }

    /** The tag's key. */
    public String key() {
        return key;
    }

    /** Whether the value has to be read after the call rather than before it. */
    public boolean isReadAfterCall() {
        return readAfterCall;
    }

    /**
     * Reads the value as text. It is empty when the value, or anything on the path to it, is {@code null}, and when reading it fails. A
     * failure is logged, as a warning the first time and at debug level afterwards, and never thrown.
     *
     * @param target
     *            the instance the method is called on, not a proxy around it
     * @param returnValue
     *            what the method returned, or what the stage it returned completed with if the tag was prepared for that. It is
     *            {@code null} before the call and when the call failed
     */
    public Optional<String> read(Object target, @Nullable Object[] arguments, @Nullable Object returnValue) {
        try {
            Object value = (Object) valueHandle.invokeExact(target, arguments, returnValue);
            return Optional.ofNullable(value).map(Object::toString);
        } catch (Throwable e) {
            logFailure(e);
            return Optional.empty();
        }
    }

    private void logFailure(Throwable failure) {
        Level level = hasWarned.getAndSet(true) ? Level.DEBUG : Level.WARN;
        LOGGER.log(level, "Cannot read tag {} of {}", key, method, failure);
    }
}
