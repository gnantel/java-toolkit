package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;

/** Tests that a bean can use both metric annotations, but not on the same method. */
class TimedAndCountedTest {

    @Test
    void stopTheApplicationFromStartingOnTheSameMethod() {
        MetricsContext.withRegistry()
                .withBean(BothOnOneMethod.class)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining("BothOnOneMethod.train(")
                                .hasMessageContaining("@Timed and @Counted can't be combined")
                                .hasMessageContaining("Keep @Timed, which counts the calls too")
                );
    }

    /** A bean with a method that has both annotations, with different names and tags. */
    static class BothOnOneMethod {
        @Timed(value = "training.duration", tags = "region=eu")
        @Counted(value = "training.jobs", tags = "size={size}")
        public void train(String size) {
        }
    }

    @Test
    void canBeUsedOnDifferentMethodsOfABean() {
        MetricsContext.withRegistry().withBean(OneOnEachMethod.class).run(context -> {
            OneOnEachMethod bean = context.getBean(OneOnEachMethod.class);
            bean.train();
            bean.cancel();

            MeterRegistry registry = context.getBean(MeterRegistry.class);
            assertThat(registry.getMeters()).hasSize(2);
            assertThat(registry.get("train_duration").timer().count()).isEqualTo(1);
            assertThat(registry.get("cancel").counter().count()).isEqualTo(1);
        });
    }

    /** A bean with a timed and a counted method. */
    static class OneOnEachMethod {
        @Timed
        public void train() {
        }

        @Counted
        public void cancel() {
        }
    }
}
