package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.StringWriter;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.WriterAppender;
import org.apache.logging.log4j.core.config.Configurator;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests that a failure to read a tag or to record a call doesn't reach the caller. */
class CountedFailureTest {
    private final Logger logger = (Logger) LogManager.getLogger("com.gerardnantel.toolkit.telemetry.interception");
    private final StringWriter logOutput = new StringWriter();
    private final Appender capturingAppender = WriterAppender.newBuilder()
            .setName("capturing")
            .setTarget(logOutput)
            .setLayout(PatternLayout.newBuilder().withPattern("%level %throwable{short.message}%n").build())
            .build();

    @BeforeEach
    void captureEvents() {
        capturingAppender.start();
        logger.addAppender(capturingAppender);
        logger.setAdditive(false);
        Configurator.setLevel(logger, Level.ALL);
    }

    @AfterEach
    void stopCapturingEvents() {
        logger.removeAppender(capturingAppender);
    }

    @Test
    void countsACallWhoseTagCannotBeRead() {
        MetricsContextFactory.withRegistry().withBean(Greeter.class).run(context -> {
            assertThat(context.getBean(Greeter.class).greet("ada")).isEqualTo("Hello ada");
            assertThat(RecordedCountReader.ofJobs(context.getBean(MeterRegistry.class)))
                    .containsOnly(Map.entry("jobs{error=false, mood=none}", 1));
        });
    }

    @Test
    void returnsTheResultOfCallsThatCannotBeRecordedAndWarnsOnce() {
        MetricsContextFactory.withoutRegistry().withBean(BrokenRegistry.class).withBean(Greeter.class).run(context -> {
            Greeter greeter = context.getBean(Greeter.class);

            assertThat(greeter.greet("ada")).isEqualTo("Hello ada");
            assertThat(greeter.greet("bob")).isEqualTo("Hello bob");
        });

        assertThat(logOutput.toString().lines()).containsExactly("WARN registry failed", "DEBUG registry failed");
    }

    @Test
    void rethrowsTheExceptionOfACallThatCannotBeRecorded() {
        IllegalStateException failure = new IllegalStateException("method failed");

        MetricsContextFactory.withoutRegistry()
                .withBean(BrokenRegistry.class)
                .withBean(Greeter.class)
                .run(context -> {
                    Throwable thrown = catchThrowable(() -> context.getBean(Greeter.class).fail(failure));
                    assertThat(thrown).isSameAs(failure).hasNoSuppressedExceptions();
                });
    }

    @Test
    void completesTheStageOfACallThatCannotBeRecorded() {
        MetricsContextFactory.withoutRegistry().withBean(BrokenRegistry.class).withBean(Greeter.class).run(context -> {
            CompletableFuture<String> greeting = new CompletableFuture<>();
            CompletableFuture<String> returned = context.getBean(Greeter.class).greetLater(greeting);
            greeting.complete("Hello ada");

            assertThat(returned).isCompletedWithValue("Hello ada");
        });

        assertThat(logOutput.toString().lines()).containsExactly("WARN registry failed");
    }

    /** A registry that can't create counters. */
    static class BrokenRegistry extends SimpleMeterRegistry {
        @Override
        protected Counter newCounter(Meter.Id id) {
            throw new IllegalStateException("registry failed");
        }
    }

    /** A bean with a tag method that throws. */
    static class Greeter {
        @Counted(value = "jobs", tags = "mood={this.mood()}")
        public String greet(String name) {
            return "Hello " + name;
        }

        @SuppressWarnings("unused")
        private String mood() {
            throw new IllegalStateException("tag failed");
        }

        @Counted("jobs")
        public void fail(RuntimeException failure) {
            throw failure;
        }

        @Counted("jobs")
        public CompletableFuture<String> greetLater(CompletableFuture<String> greeting) {
            return greeting;
        }
    }
}
