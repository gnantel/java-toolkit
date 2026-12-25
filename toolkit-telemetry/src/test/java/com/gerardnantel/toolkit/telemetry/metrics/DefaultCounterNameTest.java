package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;

/** Tests the name of a counter whose annotation doesn't give one. */
class DefaultCounterNameTest {

    @Test
    void isTheNameOfTheMethodInSnakeCase() {
        CountedContext.withRegistry().withBean(Trainer.class).run(context -> {
            Trainer trainer = context.getBean(Trainer.class);
            trainer.train();
            trainer.trainModel();
            trainer.loadHTTPConfig();
            trainer.old_style();
            trainer.blank();

            assertThat(context.getBean(MeterRegistry.class).getMeters()).extracting(Meter::getId)
                    .extracting(Meter.Id::getName)
                    .containsExactlyInAnyOrder(
                            "train_total",
                            "train_model_total",
                            "load_http_config_total",
                            "old_style_total",
                            "blank_total"
                    );
        });
    }

    /** A bean with counters that have no name. */
    static class Trainer {
        @Counted
        public void train() {
        }

        @Counted
        public void trainModel() {
        }

        @Counted
        public void loadHTTPConfig() {
        }

        @Counted
        public void old_style() {
        }

        @Counted(" ")
        public void blank() {
        }
    }
}
