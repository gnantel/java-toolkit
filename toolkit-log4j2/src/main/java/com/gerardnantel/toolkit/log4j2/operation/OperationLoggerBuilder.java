package com.gerardnantel.toolkit.log4j2.operation;

import static java.util.Objects.requireNonNull;

import java.time.Clock;
import java.util.OptionalLong;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Configures an {@link OperationLogger}. Every setting has a default: progress every {@value #DEFAULT_LOG_INTERVAL} steps with no known
 * total, failures at {@code ERROR}, through the {@code OperationLogger} logger.
 */
public final class OperationLoggerBuilder {
    private static final long DEFAULT_LOG_INTERVAL = 10;

    private final String operation;
    private boolean enabled = true;
    private Logger logger = LogManager.getLogger(OperationLogger.class);
    private long logInterval = DEFAULT_LOG_INTERVAL;
    private OptionalLong totalSteps = OptionalLong.empty();
    private Level failureLevel = Level.ERROR;
    private Clock clock = Clock.systemUTC();

    OperationLoggerBuilder(String operation) {
        this.operation = requireNonNull(operation, "operation");
    }

    /** Whether to log at all; a disabled builder builds {@link OperationLogger#noop()}. */
    public OperationLoggerBuilder enabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /** The logger the events go to. */
    public OperationLoggerBuilder logger(Logger logger) {
        this.logger = requireNonNull(logger, "logger");
        return this;
    }

    /**
     * Logs progress every {@code logInterval} completed steps.
     *
     * @throws IllegalArgumentException
     *             if {@code logInterval} is less than one
     */
    public OperationLoggerBuilder logInterval(long logInterval) {
        if (logInterval < 1) {
            throw new IllegalArgumentException("logInterval must be at least 1: " + logInterval);
        }
        this.logInterval = logInterval;
        return this;
    }

    /**
     * The operation's total number of steps, when known, which adds the {@code total} and {@code percent} fields.
     *
     * @throws IllegalArgumentException
     *             if {@code totalSteps} is negative
     */
    public OperationLoggerBuilder totalSteps(long totalSteps) {
        if (totalSteps < 0) {
            throw new IllegalArgumentException("totalSteps must not be negative: " + totalSteps);
        }
        this.totalSteps = OptionalLong.of(totalSteps);
        return this;
    }

    /** The level of the failure event, such as {@code WARN} for an operation that is retried. */
    public OperationLoggerBuilder failureLevel(Level failureLevel) {
        this.failureLevel = requireNonNull(failureLevel, "failureLevel");
        return this;
    }

    /** The clock that measures the elapsed time. */
    public OperationLoggerBuilder clock(Clock clock) {
        this.clock = requireNonNull(clock, "clock");
        return this;
    }

    /** Builds the logger, or {@link OperationLogger#noop()} when disabled. */
    public OperationLogger build() {
        if (!enabled) {
            return OperationLogger.noop();
        }
        return new StructuredOperationLogger(
                new OperationSettings(logger, operation, logInterval, totalSteps, failureLevel, clock)
        );
    }
}
