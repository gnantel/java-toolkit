package com.gerardnantel.toolkit.telemetry.tracing;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.tracing.Tracer;
import io.opentelemetry.api.trace.SpanId;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.trace.data.ExceptionEventData;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Tests the spans of traced calls: their names, parents, attributes and errors. */
class TracedTest {

    @Test
    void namesTheSpanAfterTheAnnotationOrElseTheDeclaringClassAndMethod() {
        assertThat(spansAfter(trainer -> {
            trainer.named();
            trainer.unnamed();
            trainer.blank();
            trainer.inherited();
        })).extracting(SpanData::getName).containsExactly("training", "Trainer.unnamed", "Trainer.blank", "BaseTrainer.inherited");
    }

    @Test
    void makesTheSpanCurrentDuringTheCallSoThatNestedSpansAreItsChildren() {
        List<SpanData> spans = spansAfter(trainer -> trainer.callNested(trainer::named));

        assertThat(spans).extracting(SpanData::getName).containsExactly("training", "outer");
        SpanData nested = spans.getFirst();
        SpanData outer = spans.getLast();
        assertThat(outer.getParentSpanId()).isEqualTo(SpanId.getInvalid());
        assertThat(nested.getParentSpanId()).isEqualTo(outer.getSpanId());
        assertThat(nested.getTraceId()).isEqualTo(outer.getTraceId());
    }

    @Test
    void restoresThePreviousSpanAfterTheCall() {
        TracedContext.withRecordingTracer().withBean(Trainer.class).run(context -> {
            context.getBean(Trainer.class).named();
            assertThat(context.getBean(Tracer.class).currentSpan()).isNull();

            assertThat(catchThrowable(() -> context.getBean(Trainer.class).fail(new IllegalStateException("broken")))).isNotNull();
            assertThat(context.getBean(Tracer.class).currentSpan()).isNull();
        });
    }

    @Test
    void readsAttributesBeforeAndAfterTheCall() {
        assertThat(attributesAfter(trainer -> trainer.train("job-1"))).isEqualTo(
                Map.of("region", "eu", "job", "job-1", "before", "idle", "after", "trained", "model", "job-1-model")
        );
    }

    @Test
    void leavesOutAttributesWithoutAValue() {
        assertThat(attributesAfter(trainer -> trainer.fetch(null))).isEqualTo(Map.of("region", "eu"));
    }

    private static Map<String, Object> attributesAfter(Consumer<Trainer> call) {
        return spansAfter(call).getFirst()
                .getAttributes()
                .asMap()
                .entrySet()
                .stream()
                .collect(toMap(attribute -> attribute.getKey().getKey(), Map.Entry::getValue));
    }

    @Test
    void recordsTheExceptionOfACallThatThrowsAndRethrowsIt() {
        IllegalStateException failure = new IllegalStateException("broken");

        SpanData span = spansAfter(
                trainer -> assertThat(catchThrowable(() -> trainer.fail(failure))).isSameAs(failure)
        ).getFirst();

        assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.ERROR);
        assertThat(span.getEvents()).singleElement()
                .isInstanceOfSatisfying(ExceptionEventData.class, event -> assertThat(event.getException()).isSameAs(failure));
        assertThat(span.getAttributes().isEmpty()).isTrue();
    }

    @Test
    void marksNoErrorOnACallThatReturns() {
        SpanData span = spansAfter(Trainer::named).getFirst();

        assertThat(span.getStatus().getStatusCode()).isEqualTo(StatusCode.UNSET);
        assertThat(span.getEvents()).isEmpty();
    }

    @Test
    void endsTheSpanOfAnAsynchronousMethodWhenItReturns() {
        assertThat(attributesAfter(trainer -> assertThat(trainer.trainLater(new CompletableFuture<>())).isNotDone()))
                .isEqualTo(Map.of("done", "false"));
    }

    private static List<SpanData> spansAfter(Consumer<Trainer> calls) {
        List<SpanData> spans = new ArrayList<>();
        TracedContext.withRecordingTracer().withBean(Trainer.class).run(context -> {
            calls.accept(context.getBean(Trainer.class));
            spans.addAll(context.getBean(RecordedSpans.class).all());
        });
        return spans;
    }

    /** A class whose traced method is inherited by the bean. */
    static class BaseTrainer {
        @Traced
        public void inherited() {
        }
    }

    /** A bean with traced methods. */
    @SuppressWarnings("unused")
    static class Trainer extends BaseTrainer {
        private String state = "idle";

        @Traced("training")
        public void named() {
        }

        @Traced
        public void unnamed() {
        }

        @Traced(" ")
        public void blank() {
        }

        @Traced("outer")
        public void callNested(Runnable nested) {
            nested.run();
        }

        @Traced(tags = {"region=eu", "job={jobId}", "before={this.state}", "after={+this.state}", "model={return}"})
        public String train(String jobId) {
            state = "trained";
            return jobId + "-model";
        }

        @Traced(tags = {"region=eu", "id={id}", "result={return}"})
        public @Nullable String fetch(@Nullable String id) {
            return id;
        }

        @Traced(tags = "done={return.isDone()}")
        public CompletableFuture<String> trainLater(CompletableFuture<String> training) {
            return training;
        }

        @Traced(tags = "result={return}")
        public String fail(RuntimeException failure) {
            throw failure;
        }
    }
}
