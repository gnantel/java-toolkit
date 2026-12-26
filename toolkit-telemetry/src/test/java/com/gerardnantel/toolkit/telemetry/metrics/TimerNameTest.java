package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;

/** Tests the names of timers. */
class TimerNameTest {

    @Test
    void isTheNameOfTheMethodWithASuffixByDefault() {
        MetricsContextFactory.withRegistry().withBean(Trainer.class).run(context -> {
            context.getBean(Trainer.class).trainModel();

            assertThat(context.getBean(MeterRegistry.class).get("train_model_duration").timer().count()).isEqualTo(1);
        });
    }

    @Test
    void differsFromThatOfACounterOfAMethodWithTheSameName() {
        MetricsContextFactory.withRegistry().withBean(Trainer.class).withBean(CountedTrainer.class).run(context -> {
            context.getBean(Trainer.class).trainModel();
            context.getBean(CountedTrainer.class).trainModel();

            MeterRegistry registry = context.getBean(MeterRegistry.class);
            assertThat(registry.get("train_model_duration").timer().count()).isEqualTo(1);
            assertThat(registry.get("train_model").counter().count()).isEqualTo(1);
        });
    }

    /** A bean whose counter has no name, and whose method is called like that of the timed one. */
    static class CountedTrainer {
        @Counted
        public void trainModel() {
        }
    }

    /** A bean whose timer has no name. */
    static class Trainer {
        @Timed
        public void trainModel() {
        }
    }

    @Test
    void startsWithTheNamespace() {
        MetricsContextFactory.withRegistry().withBean(TrainingService.class).run(context -> {
            TrainingService service = context.getBean(TrainingService.class);
            service.trainModel();
            service.evaluate();

            MeterRegistry registry = context.getBean(MeterRegistry.class);
            assertThat(registry.get("training.train_model_duration").timer().count()).isEqualTo(1);
            assertThat(registry.get("training.evaluation").timer().count()).isEqualTo(1);
        });
    }

    /** A bean whose class has a namespace. */
    @MetricNamespace("training")
    static class TrainingService {
        @Timed
        public void trainModel() {
        }

        @Timed("evaluation")
        public void evaluate() {
        }
    }
}
