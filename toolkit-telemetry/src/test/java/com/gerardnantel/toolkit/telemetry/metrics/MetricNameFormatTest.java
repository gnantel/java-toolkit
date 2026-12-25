package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Tests which metric names are accepted, and that any other stops the application from starting. */
class MetricNameFormatTest {

    @Test
    void acceptsSeveralPartsInTheNamespaceAndTheName() {
        MetricsContext.withRegistry().withBean(DottedNames.class).run(context -> {
            context.getBean(DottedNames.class).train();

            assertThat(context.getBean(MeterRegistry.class).get("app.training.jobs_v2.done").counter().count()).isEqualTo(1);
        });
    }

    /** A bean whose namespace and metric both have several parts. */
    @MetricNamespace("app.training")
    static class DottedNames {
        @Counted("jobs_v2.done")
        public void train() {
        }
    }

    @ParameterizedTest
    @MethodSource("beansWithAnInvalidName")
    void rejectsAnInvalidName(Class<?> beanClass, String invalidName) {
        MetricsContext.withRegistry()
                .withBean(beanClass)
                .run(
                        context -> assertThat(context).getFailure()
                                .hasMessageContaining(beanClass.getSimpleName() + ".train")
                                .hasMessageContaining("the metric name \"" + invalidName + "\" is invalid")
                                .hasMessageContaining("must start with an ASCII letter")
                                .hasMessageContaining("give the metric an explicit name")
                );
    }

    static Stream<Arguments> beansWithAnInvalidName() {
        return Stream.of(
                arguments(NamespaceWithSpace.class, "my training.train"),
                arguments(NamespaceWithEmptyPart.class, "training..train"),
                arguments(NameWithHyphen.class, "training-jobs"),
                arguments(NameWithLeadingDigit.class, "training.1st"),
                arguments(MethodWithDollar.class, "train_$_model")
        );
    }

    /** A bean whose namespace has a space. */
    @MetricNamespace("my training")
    static class NamespaceWithSpace {
        @Counted
        public void train() {
        }
    }

    /** A bean whose namespace ends with a dot. */
    @MetricNamespace("training.")
    static class NamespaceWithEmptyPart {
        @Counted
        public void train() {
        }
    }

    /** A bean whose explicit name has a hyphen. */
    static class NameWithHyphen {
        @Counted("training-jobs")
        public void train() {
        }
    }

    /** A bean whose explicit name has a part that starts with a digit. */
    static class NameWithLeadingDigit {
        @Counted("training.1st")
        public void train() {
        }
    }

    /** A bean whose method has a name that doesn't make a valid metric name. */
    static class MethodWithDollar {
        @Counted
        public void train$model() {
        }
    }
}
