package com.gerardnantel.toolkit.telemetry.tracing;

import static org.assertj.core.api.Assertions.assertThat;

import com.gerardnantel.toolkit.telemetry.metrics.Counted;
import com.gerardnantel.toolkit.telemetry.metrics.CountedAutoConfiguration;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;

/** Tests a method with both annotations, whose call is counted while its span is current. */
class TracedAndCountedTest {

    @Test
    void countsTheCallInsideItsSpan() {
        TracedContext.withRecordingTracer()
                .withConfiguration(AutoConfigurations.of(CountedAutoConfiguration.class))
                .withBean(SimpleMeterRegistry.class)
                .withBean(Trainer.class)
                .run(context -> {
                    context.getBean(Trainer.class).train();

                    SpanData span = context.getBean(RecordedSpans.class).all().getFirst();
                    assertThat(
                            context.getBean(MeterRegistry.class)
                                    .get("jobs")
                                    .tags("before", span.getSpanId(), "after", span.getSpanId())
                                    .counter()
                                    .count()
                    ).isEqualTo(1);
                });
    }

    /** A bean whose counter has the span that is current right before and right after the call as tags. */
    static class Trainer {
        private final Tracer tracer;

        Trainer(Tracer tracer) {
            this.tracer = tracer;
        }

        @Counted(value = "jobs", tags = {"before={this.currentSpanId()}", "after={+this.currentSpanId()}"})
        @Traced
        public void train() {
        }

        @SuppressWarnings("unused")
        private String currentSpanId() {
            Span currentSpan = Objects.requireNonNull(tracer.currentSpan());
            return currentSpan.context().spanId();
        }
    }
}
