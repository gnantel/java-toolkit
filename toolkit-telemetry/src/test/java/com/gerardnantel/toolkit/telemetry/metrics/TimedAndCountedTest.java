package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;

/** Tests that a bean can use both metric annotations, but not on the same method. */
class TimedAndCountedTest {

    @Test
    void stopTheApplicationFromStartingOnTheSameMethod() {
        MetricsContextFactory.withRegistry()
                .withBean(BeanWithTimedAndCountedMethod.class)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining("BeanWithTimedAndCountedMethod.train(")
                                .hasMessageContaining("@Timed and @Counted can't be combined")
                                .hasMessageContaining("Keep @Timed, which counts the calls too")
                );
    }

    /** A bean with a method that has both annotations, with different names and tags. */
    static class BeanWithTimedAndCountedMethod {
        @Timed(value = "training.duration", tags = "region=eu")
        @Counted(value = "training.jobs", tags = "size={size}")
        public void train(String size) {
        }
    }

    @Test
    void canBeUsedOnDifferentMethodsOfABean() {
        MetricsContextFactory.withRegistry().withBean(BeanWithSeparateTimedAndCountedMethods.class).run(context -> {
            BeanWithSeparateTimedAndCountedMethods bean = context.getBean(BeanWithSeparateTimedAndCountedMethods.class);
            bean.train();
            bean.cancel();

            MeterRegistry registry = context.getBean(MeterRegistry.class);
            assertThat(registry.getMeters()).hasSize(2);
            assertThat(registry.get("train_duration").timer().count()).isEqualTo(1);
            assertThat(registry.get("cancel").counter().count()).isEqualTo(1);
        });
    }

    /** A bean with a timed and a counted method. */
    static class BeanWithSeparateTimedAndCountedMethods {
        @Timed
        public void train() {
        }

        @Counted
        public void cancel() {
        }
    }
}
