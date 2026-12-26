package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that {@code return} can be the value that a method's stage completes with, checked against the stage's type argument. */
class StageValueTest {
    private static final Job JOB = new Job("job-1");

    @ParameterizedTest
    @ValueSource(strings = {"future", "stage", "wildcard", "subclass", "inherited", "severalBounds", "raw"})
    void readsTheValueOfTheStage(String methodName) {
        assertThat(prepare(methodName, "job={return.name}").read(new JobService(), new Object[0], JOB)).contains("job-1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"future", "stage", "wildcard", "subclass", "inherited", "severalBounds"})
    void rejectsAnUnknownPropertyOfTheValue(String methodName) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(methodName, "job={return.nmae}"))
                .withMessageContaining("Job has no readable property nmae");
    }

    @Test
    void rejectsAPropertyOfAStageWithoutAValue() {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare("empty", "job={return.name}"))
                .withMessageContaining("Void has no readable property name");
    }

    private static TagReader prepare(String methodName, String tag) {
        return Arrays.stream(JobService.class.getMethods())
                .filter(method -> method.getName().equals(methodName))
                .map(
                        method -> TagReaderFactory.prepareForCompletion(TaggedMethod.withOwnTags(method, JobService.class), List.of(tag))
                                .getFirst()
                )
                .findFirst()
                .orElseThrow();
    }

    /** The value that the stages complete with. */
    record Job(String name) {
    }

    /** A stage whose type argument is that of its superclass. */
    static class JobFuture extends CompletableFuture<Job> {
    }

    /** A class whose method returns whatever type its subclass chooses. */
    static class Source<T> {
        public T inherited() {
            throw new UnsupportedOperationException();
        }
    }

    /** A bean whose methods return a stage. The tests call none of them. */
    static class JobService extends Source<CompletableFuture<Job>> {
        public CompletableFuture<Job> future() {
            return new CompletableFuture<>();
        }

        public CompletionStage<Job> stage() {
            return future();
        }

        public CompletableFuture<? extends Job> wildcard() {
            return future();
        }

        public JobFuture subclass() {
            return new JobFuture();
        }

        public <T extends Runnable & CompletionStage<Job>> T severalBounds(T stage) {
            return stage;
        }

        @SuppressWarnings("rawtypes")
        public CompletableFuture raw() {
            return future();
        }

        public CompletableFuture<Void> empty() {
            return new CompletableFuture<>();
        }
    }
}
