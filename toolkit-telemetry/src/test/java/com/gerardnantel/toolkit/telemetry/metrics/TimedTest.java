package com.gerardnantel.toolkit.telemetry.metrics;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.runner.ContextConsumer;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;

/** Tests what is timed, on beans behind a proxy of their class and behind one of their interface. */
@ParameterizedClass
@ValueSource(booleans = {true, false})
class TimedTest {
    private final boolean isClassProxied;

    TimedTest(boolean isClassProxied) {
        this.isClassProxied = isClassProxied;
    }

    @Test
    void recordsTheDurationOfTheMethodWithoutThatOfReadingTags() {
        runWithTrainer(context -> {
            Stopwatch stopwatch = new Stopwatch();
            context.getBean(Trainer.class).train(stopwatch);

            assertThat(context.getBean(MeterRegistry.class).get("training.duration").timer().totalTime(NANOSECONDS))
                    .isBetween((double) stopwatch.nanosInsideMethod(), (double) stopwatch.nanosBetweenTags());
        });
    }

    @Test
    void recordsTheDurationOfAMethodThatThrowsWithoutThatOfReadingTags() {
        runWithTrainer(context -> {
            Stopwatch stopwatch = new Stopwatch();
            IllegalStateException failure = new IllegalStateException("broken");

            assertThat(catchThrowable(() -> context.getBean(Trainer.class).fail(stopwatch, failure))).isSameAs(failure);
            Timer timer = context.getBean(MeterRegistry.class).get("failures").tags("error", "true", "result", "none").timer();
            assertThat(timer.count()).isEqualTo(1);
            assertThat(timer.totalTime(NANOSECONDS))
                    .isBetween((double) stopwatch.nanosInsideMethod(), (double) stopwatch.nanosBetweenTags());
        });
    }

    @Test
    void recordsEachCallWithItsTags() {
        runWithTrainer(context -> {
            Trainer trainer = context.getBean(Trainer.class);
            trainer.evaluate("small");
            trainer.evaluate("small");
            trainer.evaluate("large");

            MeterRegistry registry = context.getBean(MeterRegistry.class);
            assertThat(registry.get("evaluations").timers()).hasSize(2);
            assertThat(evaluationCount(registry, "small")).isEqualTo(2);
            assertThat(evaluationCount(registry, "large")).isEqualTo(1);
        });
    }

    private static long evaluationCount(MeterRegistry registry, String size) {
        return registry.get("evaluations")
                .tags("region", "eu", "size", size, "owner", "ada", "result", size + "-model", "error", "false")
                .timer()
                .count();
    }

    private void runWithTrainer(ContextConsumer<AssertableApplicationContext> test) {
        MetricsContextFactory.withRegistry()
                .withBean(TimedTrainer.class)
                .withPropertyValues("spring.aop.proxy-target-class=" + isClassProxied)
                .run(context -> {
                    Trainer trainer = context.getBean(Trainer.class);
                    assertThat(AopUtils.isAopProxy(trainer)).isTrue();
                    assertThat(AopUtils.isCglibProxy(trainer)).isEqualTo(isClassProxied);
                    test.accept(context);
                });
    }

    /**
     * The times at which a call reaches its tags and its method. They bound the recorded duration, whatever the speed of the machine: it
     * covers the whole method, and lies between the end of the tag read before the call and the start of the one read after it. Reading a
     * tag is slow, so that including it exceeds the upper bound.
     */
    static class Stopwatch {
        private static final long TAG_READ_DELAY_NANOS = 20_000_000;

        private long tagReadBeforeCallEndNanos;
        private long methodStartNanos;
        private long methodEndNanos;
        private long tagReadAfterCallStartNanos;

        String readTagBeforeCall() {
            LockSupport.parkNanos(TAG_READ_DELAY_NANOS);
            tagReadBeforeCallEndNanos = System.nanoTime();
            return "before";
        }

        void recordMethodTimes() {
            methodStartNanos = System.nanoTime();
            Thread.onSpinWait();
            methodEndNanos = System.nanoTime();
        }

        String readTagAfterCall() {
            tagReadAfterCallStartNanos = System.nanoTime();
            LockSupport.parkNanos(TAG_READ_DELAY_NANOS);
            return "after";
        }

        long nanosInsideMethod() {
            return methodEndNanos - methodStartNanos;
        }

        long nanosBetweenTags() {
            return tagReadAfterCallStartNanos - tagReadBeforeCallEndNanos;
        }
    }

    /** The interface of a bean, for a proxy to implement. */
    interface Trainer {
        void train(Stopwatch stopwatch);

        String fail(Stopwatch stopwatch, RuntimeException failure);

        String evaluate(String size);
    }

    /** A bean with timed methods. */
    static class TimedTrainer implements Trainer {
        @SuppressWarnings("unused")
        private final String owner = "ada";

        @Override
        @Timed(value = "training.duration", tags = {"before={stopwatch.readTagBeforeCall()}", "after={+stopwatch.readTagAfterCall()}"})
        public void train(Stopwatch stopwatch) {
            stopwatch.recordMethodTimes();
        }

        @Override
        @Timed(
                value = "failures",
                tags = {"before={stopwatch.readTagBeforeCall()}", "after={+stopwatch.readTagAfterCall()}", "result={return}"}
        )
        public String fail(Stopwatch stopwatch, RuntimeException failure) {
            stopwatch.recordMethodTimes();
            throw failure;
        }

        @Override
        @Timed(value = "evaluations", tags = {"region=eu", "size={size}", "owner={this.owner}", "result={return}"})
        public String evaluate(String size) {
            return size + "-model";
        }
    }
}
