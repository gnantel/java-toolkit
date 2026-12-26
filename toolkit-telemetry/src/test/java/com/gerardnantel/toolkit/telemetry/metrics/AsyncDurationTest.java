package com.gerardnantel.toolkit.telemetry.metrics;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

/** Tests that the time of an asynchronous call lasts until its stage completes. */
class AsyncDurationTest {

    @Test
    void recordsTheTimeUntilTheStageCompletes() {
        MetricsContextFactory.withRegistry().withBean(Trainer.class).run(context -> {
            CompletableFuture<String> training = new CompletableFuture<>();
            long callStartNanos = System.nanoTime();
            CompletableFuture<String> returned = context.getBean(Trainer.class).train(training);
            long returnNanos = System.nanoTime();
            // A recorded time that ended when the method returned would then be too short.
            long callDurationNanos = returnNanos - callStartNanos;
            waitLongerThan(callDurationNanos);
            long completionNanos = System.nanoTime();
            returned.complete("done");

            assertThat(context.getBean(MeterRegistry.class).get("training").timer().totalTime(NANOSECONDS))
                    .isGreaterThanOrEqualTo((double) (completionNanos - returnNanos));
        });
    }

    private static void waitLongerThan(long nanos) {
        long startNanos = System.nanoTime();
        while (System.nanoTime() - startNanos <= nanos) {
            Thread.onSpinWait();
        }
    }

    /** A bean with a timed asynchronous method. */
    static class Trainer {
        @Timed("training")
        public CompletableFuture<String> train(CompletableFuture<String> training) {
            return training;
        }
    }
}
