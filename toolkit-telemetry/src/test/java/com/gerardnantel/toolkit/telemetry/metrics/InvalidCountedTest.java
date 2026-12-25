package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that a mistake in the annotation stops the application from starting, with a message that says where it is. */
class InvalidCountedTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsAnInvalidTagOnAnyMethodOfTheBean(boolean isClassProxied) {
        MetricsContext.withRegistry()
                .withPropertyValues("spring.aop.proxy-target-class=" + isClassProxied)
                .withBean(UnknownParameter.class)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining("job={unknown}")
                                .hasMessageContaining("UnknownParameter.invalid(")
                                .hasMessageContaining("no parameter unknown")
                );
    }

    /** A bean whose first annotated method is valid and whose second is not. */
    static class UnknownParameter implements Runnable {
        @Override
        @Counted("valid")
        public void run() {
        }

        @Counted(value = "invalid", tags = "job={unknown}")
        public void invalid(String jobId) {
        }
    }

    @Test
    void rejectsAnUnknownPropertyOfAnAsynchronousResult() {
        MetricsContext.withRegistry()
                .withBean(AsyncTrainer.class)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining("status={return.staus}")
                                .hasMessageContaining("AsyncTrainer.train(")
                                .hasMessageContaining("Job has no readable property staus")
                );
    }

    /** The value that a stage completes with. */
    record Job(String status) {
    }

    /** A bean whose tag misspells a property of the stage's value. */
    static class AsyncTrainer {
        @Counted(value = "jobs", tags = "status={return.staus}")
        public CompletableFuture<Job> train() {
            return new CompletableFuture<>();
        }
    }

    @Test
    void rejectsATagWithTheKeyOfTheErrorTag() {
        MetricsContext.withRegistry()
                .withBean(ReservedKey.class)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining("error={cause}")
                                .hasMessageContaining("ReservedKey.report(")
                                .hasMessageContaining("the key \"error\" is reserved")
                );
    }

    /** A bean with a tag that has the key of the one that is always there. */
    static class ReservedKey {
        @Counted(value = "reports", tags = "error={cause}")
        public void report(String cause) {
        }
    }

    @ParameterizedTest
    @ValueSource(classes = {FinalMethod.class, PrivateMethod.class, StaticMethod.class})
    void rejectsAMethodThatAProxyCannotIntercept(Class<?> beanClass) {
        MetricsContext.withRegistry()
                .withBean(beanClass)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining(beanClass.getSimpleName() + ".get(")
                                .hasMessageContaining("private, static or final")
                );
    }

    /** A bean whose counted method is final, although its interface declares it. */
    static class FinalMethod implements Supplier<String> {
        @Override
        @Counted("reports")
        public final String get() {
            return "report";
        }
    }

    /** A bean whose counted method is private. */
    static class PrivateMethod {
        @Counted("reports")
        @SuppressWarnings("unused")
        private void get() {
        }
    }

    /** A bean whose counted method is static. */
    static class StaticMethod {
        @Counted("reports")
        public static void get() {
        }
    }
}
