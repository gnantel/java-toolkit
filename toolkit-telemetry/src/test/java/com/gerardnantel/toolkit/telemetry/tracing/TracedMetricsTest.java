package com.gerardnantel.toolkit.telemetry.tracing;

import static org.assertj.core.api.Assertions.assertThat;

import com.gerardnantel.toolkit.telemetry.metrics.Counted;
import com.gerardnantel.toolkit.telemetry.metrics.MetricsAutoConfiguration;
import com.gerardnantel.toolkit.telemetry.metrics.Timed;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.search.RequiredSearch;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;

/** Tests methods with a metric annotation too, whose calls are recorded in the metric while their span is current. */
class TracedMetricsTest {

    @Test
    void countsTheCallInsideItsSpan() {
        contextWithMetrics().run(context -> {
            context.getBean(Trainer.class).train();

            assertThat(metricInsideTheSpan(context, "jobs").counter().count()).isEqualTo(1);
        });
    }

    @Test
    void timesTheCallInsideItsSpan() {
        contextWithMetrics().run(context -> {
            context.getBean(Trainer.class).evaluate();

            assertThat(metricInsideTheSpan(context, "evaluations").timer().count()).isEqualTo(1);
        });
    }

    private static ApplicationContextRunner contextWithMetrics() {
        return TracedContextFactory.withRecordingTracer()
                .withConfiguration(AutoConfigurations.of(MetricsAutoConfiguration.class))
                .withBean(SimpleMeterRegistry.class)
                .withBean(Trainer.class);
    }

    private static RequiredSearch metricInsideTheSpan(ApplicationContext context, String name) {
        String spanId = context.getBean(RecordedSpans.class).all().getFirst().getSpanId();
        return context.getBean(MeterRegistry.class).get(name).tags("before", spanId, "after", spanId);
    }

    /** A bean whose metrics have the span that is current right before and right after the call as tags. */
    static class Trainer {
        private final Tracer tracer;

        Trainer(Tracer tracer) {
            this.tracer = tracer;
        }

        @Counted(value = "jobs", tags = {"before={this.currentSpanId()}", "after={+this.currentSpanId()}"})
        @Traced
        public void train() {
        }

        @Timed(value = "evaluations", tags = {"before={this.currentSpanId()}", "after={+this.currentSpanId()}"})
        @Traced
        public void evaluate() {
        }

        @SuppressWarnings("unused")
        private String currentSpanId() {
            Span currentSpan = Objects.requireNonNull(tracer.currentSpan());
            return currentSpan.context().spanId();
        }
    }
}
