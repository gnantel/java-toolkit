package com.gerardnantel.toolkit.log4j2.operation;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The {@link OperationLogger} that emits {@link OperationEvent}s. Steps are counted atomically so that parallel workers can report progress
 * on one logger.
 */
final class StructuredOperationLogger implements OperationLogger {
    private final OperationSettings settings;
    private final AtomicLong completedSteps = new AtomicLong();
    private volatile Instant startedAt;

    StructuredOperationLogger(OperationSettings settings) {
        this.settings = settings;
        this.startedAt = settings.clock().instant();
    }

    @Override
    public void start() {
        startedAt = settings.clock().instant();
        settings.logger().info(withTotal(newEvent("started")));
    }

    private OperationEvent newEvent(String eventName) {
        return new OperationEvent(eventName, settings.operation());
    }

    private OperationEvent withTotal(OperationEvent event) {
        settings.totalSteps().ifPresent(total -> event.with("total", total));
        return event;
    }

    @Override
    public void reportProgress() {
        long completed = completedSteps.incrementAndGet();
        if (completed % settings.logInterval() == 0) {
            settings.logger().info(eventWithProgress("progress", completed));
        }
    }

    private OperationEvent eventWithProgress(String eventName, long completed) {
        return withPercent(withTotal(newEvent(eventName).with("completed", completed)), completed)
                .with("elapsedMs", elapsedMillis());
    }

    private OperationEvent withPercent(OperationEvent event, long completed) {
        settings.totalSteps().ifPresent(total -> event.with("percent", percentOf(completed, total)));
        return event;
    }

    private static long percentOf(long completed, long total) {
        return total == 0 ? 100 : completed * 100 / total;
    }

    private long elapsedMillis() {
        return Duration.between(startedAt, settings.clock().instant()).toMillis();
    }

    @Override
    public void complete() {
        settings.logger().info(eventWithProgress("completed", completedSteps.get()));
    }

    @Override
    public void fail(Throwable failure) {
        settings.logger().log(settings.failureLevel(), eventWithProgress("failed", completedSteps.get()), failure);
    }
}
