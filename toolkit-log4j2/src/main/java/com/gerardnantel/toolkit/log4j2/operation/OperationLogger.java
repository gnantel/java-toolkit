package com.gerardnantel.toolkit.log4j2.operation;

/**
 * Logs the progress of a long-running operation as structured events: when it starts, every few steps while it runs, and when it completes
 * or fails.
 *
 * <p>
 * Each event is a {@link org.apache.logging.log4j.message.MapMessage} whose fields (such as {@code operation}, {@code completed},
 * {@code total}, {@code percent} and {@code elapsedMs}) a structured layout writes as JSON. Implementations are safe to share between
 * threads.
 */
public interface OperationLogger {
    /**
     * Starts building a logger for the named operation.
     *
     * @param operation
     *            the operation's name, logged in every event's {@code operation} field
     */
    static OperationLoggerBuilder builder(String operation) {
        return new OperationLoggerBuilder(operation);
    }

    /** Returns a logger that logs nothing, for callers that make progress logging optional. */
    static OperationLogger noop() {
        return NoopOperationLogger.INSTANCE;
    }

    /** Logs that the operation started and restarts its elapsed time. */
    void start();

    /** Counts one completed step, and logs the progress when the count reaches a log interval. */
    void reportProgress();

    /** Logs that the operation completed. */
    void complete();

    /**
     * Logs that the operation failed, with the failure attached, at the failure level.
     *
     * @param failure
     *            the exception that stopped the operation
     */
    void fail(Throwable failure);
}
