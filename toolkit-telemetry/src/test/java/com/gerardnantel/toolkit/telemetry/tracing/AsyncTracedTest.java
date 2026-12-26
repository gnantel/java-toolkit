package com.gerardnantel.toolkit.telemetry.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.tracing.Tracer;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.trace.data.ExceptionEventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;

/** Tests that the span of an asynchronous method ends when its stage completes, but is only current until the method returns. */
class AsyncTracedTest {
    private final CompletableFuture<String> training = new CompletableFuture<>();
    private final IllegalStateException failure = new IllegalStateException("broken");

    @Test
    void endsTheSpanWhenTheStageCompletes() {
        runWithTrainer(context -> {
            assertThat(train(context, () -> training)).isSameAs(training);
            assertThat(context.getBean(RecordedSpans.class).all()).isEmpty();

            training.complete("model-1");

            assertSucceeded(onlySpan(context), "model-1");
        });
    }

    @Test
    void endsTheSpanWhenAnotherThreadCompletesTheStage() {
        runWithTrainer(context -> {
            assertThat(train(context, () -> training)).isNotDone();

            CompletableFuture.runAsync(() -> training.complete("model-1")).join();

            assertSucceeded(onlySpan(context), "model-1");
        });
    }

    @Test
    void makesTheSpanCurrentOnlyUntilTheMethodReturns() {
        runWithTrainer(context -> {
            Tracer tracer = context.getBean(Tracer.class);
            CompletableFuture<String> returned = train(context, () -> {
                assertThat(tracer.currentSpan()).isNotNull();
                return training;
            });

            assertThat(returned).isNotDone();
            assertThat(tracer.currentSpan()).isNull();
        });
    }

    @Test
    void recordsTheOriginalExceptionOfAStageThatFails() {
        runWithTrainer(context -> {
            assertThat(train(context, () -> training.thenApply(String::trim))).isNotDone();

            training.completeExceptionally(failure);

            assertFailed(onlySpan(context), failure);
        });
    }

    @Test
    void marksTheSpanAsAnErrorWhenTheCallerCancelsTheStage() {
        runWithTrainer(context -> {
            train(context, () -> training).cancel(true);

            assertThat(training).isCancelled();
            assertThat(onlySpan(context).getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        });
    }

    @Test
    void endsTheSpanAtOnceWhenTheStageIsAlreadyComplete() {
        runWithTrainer(context -> {
            assertThat(train(context, () -> CompletableFuture.completedFuture("model-1"))).isCompleted();

            assertSucceeded(onlySpan(context), "model-1");
            assertThat(context.getBean(Tracer.class).currentSpan()).isNull();
        });
    }

    @Test
    void endsTheSpanAtOnceWhenTheMethodThrows() {
        runWithTrainer(context -> {
            Throwable thrown = catchThrowable(() -> train(context, () -> {
                throw failure;
            }));

            assertThat(thrown).isSameAs(failure);
            assertFailed(onlySpan(context), failure);
            assertThat(context.getBean(Tracer.class).currentSpan()).isNull();
        });
    }

    private static void assertFailed(SpanData span, Throwable failure) {
        assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(span.getEvents()).singleElement()
                .isInstanceOfSatisfying(ExceptionEventData.class, event -> assertThat(event.getException()).isSameAs(failure));
        assertThat(span.getAttributes().isEmpty()).isTrue();
    }

    @Test
    void endsTheSpanAtOnceWhenTheMethodReturnsNull() {
        runWithTrainer(context -> {
            assertThat(train(context, () -> null)).isNull();

            assertSucceeded(onlySpan(context), null);
            assertThat(context.getBean(Tracer.class).currentSpan()).isNull();
        });
    }

    private static void runWithTrainer(Consumer<ApplicationContext> test) {
        TracedContextFactory.withRecordingTracer().withBean(Trainer.class).run(test::accept);
    }

    private static CompletableFuture<String> train(ApplicationContext context, Supplier<@Nullable CompletableFuture<String>> work) {
        return context.getBean(Trainer.class).train(work);
    }

    private static SpanData onlySpan(ApplicationContext context) {
        assertThat(context.getBean(RecordedSpans.class).all()).hasSize(1);
        return context.getBean(RecordedSpans.class).all().getFirst();
    }

    private static void assertSucceeded(SpanData span, @Nullable String model) {
        assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.UNSET);
        assertThat(span.getEvents()).isEmpty();
        assertThat(span.getAttributes().get(AttributeKey.stringKey("model"))).isEqualTo(model);
    }

    /** A bean with a traced asynchronous method. */
    static class Trainer {
        @Traced(tags = "model={return}")
        public @Nullable CompletableFuture<String> train(Supplier<@Nullable CompletableFuture<String>> work) {
            return work.get();
        }
    }
}
