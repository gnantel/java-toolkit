package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that both metric annotations record a call of an asynchronous method when its stage completes. */
@ParameterizedClass
@ValueSource(classes = {AsyncMetricsTest.CountedTrainer.class, AsyncMetricsTest.TimedTrainer.class})
class AsyncMetricsTest {
    private static final String SUCCESS = "jobs{after=trained, before=idle, error=false, status=done}";
    private static final String FAILURE = "jobs{after=trained, before=idle, error=true, status=none}";

    private final Class<? extends Trainer> trainerClass;
    private final CompletableFuture<Job> training = new CompletableFuture<>();
    private final Progress progress = new Progress();

    AsyncMetricsTest(Class<? extends Trainer> trainerClass) {
        this.trainerClass = trainerClass;
    }

    @Test
    void recordsACallWhenItsStageCompletes() {
        runWithTrainer((trainer, registry) -> {
            CompletableFuture<Job> returned = trainer.train(progress, () -> training);
            assertThat(returned).isSameAs(training);
            assertThat(RecordedCountReader.ofJobs(registry)).isEmpty();

            progress.state = "trained";
            training.complete(new Job("done"));

            assertThat(RecordedCountReader.ofJobs(registry)).containsOnly(Map.entry(SUCCESS, 1));
        });
    }

    @Test
    void recordsAFailureWhenItsStageFails() {
        IllegalStateException failure = new IllegalStateException("broken");

        runWithTrainer((trainer, registry) -> {
            CompletableFuture<Job> returned = trainer.train(progress, () -> training);
            progress.state = "trained";
            training.completeExceptionally(failure);

            assertThat(catchThrowable(returned::join)).isInstanceOf(CompletionException.class).cause().isSameAs(failure);
            assertThat(RecordedCountReader.ofJobs(registry)).containsOnly(Map.entry(FAILURE, 1));
        });
    }

    @Test
    void recordsAFailureWhenTheCallerCancelsTheStage() {
        runWithTrainer((trainer, registry) -> {
            CompletableFuture<Job> returned = trainer.train(progress, () -> training);
            progress.state = "trained";
            returned.cancel(true);

            assertThat(training).isCancelled();
            assertThat(RecordedCountReader.ofJobs(registry)).containsOnly(Map.entry(FAILURE, 1));
        });
    }

    @Test
    void recordsACallAtOnceWhenItsStageIsAlreadyComplete() {
        training.complete(new Job("done"));

        runWithTrainer((trainer, registry) -> {
            assertThat(trainer.train(progress, () -> training)).isSameAs(training);

            assertThat(RecordedCountReader.ofJobs(registry))
                    .containsOnly(Map.entry("jobs{after=idle, before=idle, error=false, status=done}", 1));
        });
    }

    @Test
    void recordsACallAtOnceWhenTheMethodThrows() {
        IllegalStateException failure = new IllegalStateException("broken");

        runWithTrainer((trainer, registry) -> {
            Throwable thrown = catchThrowable(() -> trainer.train(progress, () -> {
                throw failure;
            }));

            assertThat(thrown).isSameAs(failure);
            assertThat(RecordedCountReader.ofJobs(registry))
                    .containsOnly(Map.entry("jobs{after=idle, before=idle, error=true, status=none}", 1));
        });
    }

    @Test
    void recordsACallAtOnceWhenTheMethodReturnsNull() {
        runWithTrainer((trainer, registry) -> {
            assertThat(trainer.train(progress, () -> null)).isNull();

            assertThat(RecordedCountReader.ofJobs(registry))
                    .containsOnly(Map.entry("jobs{after=idle, before=idle, error=false, status=none}", 1));
        });
    }

    private void runWithTrainer(BiConsumer<Trainer, MeterRegistry> test) {
        MetricsContextFactory.withRegistry()
                .withBean(trainerClass)
                .run(context -> test.accept(context.getBean(Trainer.class), context.getBean(MeterRegistry.class)));
    }

    /** What a job's training results in. */
    record Job(String status) {
    }

    /** What changes while a job is trained. */
    static class Progress {
        private String state = "idle";
    }

    /** An asynchronous method for each annotation to record. */
    interface Trainer {
        @Nullable
        CompletableFuture<Job> train(Progress progress, Supplier<@Nullable CompletableFuture<Job>> work);
    }

    /** A bean with a counted asynchronous method. */
    static class CountedTrainer implements Trainer {
        @Override
        @Counted(value = "jobs", tags = {"before={progress.state}", "after={+progress.state}", "status={return.status}"})
        public @Nullable CompletableFuture<Job> train(Progress progress, Supplier<@Nullable CompletableFuture<Job>> work) {
            return work.get();
        }
    }

    /** A bean with a timed asynchronous method. */
    static class TimedTrainer implements Trainer {
        @Override
        @Timed(value = "jobs", tags = {"before={progress.state}", "after={+progress.state}", "status={return.status}"})
        public @Nullable CompletableFuture<Job> train(Progress progress, Supplier<@Nullable CompletableFuture<Job>> work) {
            return work.get();
        }
    }
}
