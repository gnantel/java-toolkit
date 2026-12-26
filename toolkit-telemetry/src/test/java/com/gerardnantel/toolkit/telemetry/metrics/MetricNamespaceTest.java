package com.gerardnantel.toolkit.telemetry.metrics;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Tests the names of metrics with and without a namespace, on beans behind a proxy of their class and behind one of their interface. */
@ParameterizedClass
@ValueSource(booleans = {true, false})
class MetricNamespaceTest {
    private final boolean isClassProxied;

    MetricNamespaceTest(boolean isClassProxied) {
        this.isClassProxied = isClassProxied;
    }

    @Test
    void prefixesDefaultAndExplicitNames() {
        assertThat(countsAfterCalling(TrainingService.class))
                .containsOnly(Map.entry("training.train_model", 1), Map.entry("training.cancellations", 1));
    }

    @Test
    void leavesNamesAsTheyAreWithoutANamespace() {
        assertThat(countsAfterCalling(PlainService.class)).containsOnly(Map.entry("train_model", 1), Map.entry("cancellations", 1));
    }

    @Test
    void isInheritedBySubclasses() {
        assertThat(countsAfterCalling(InheritingService.class))
                .containsOnly(Map.entry("training.train_model", 1), Map.entry("training.cancellations", 1));
    }

    @Test
    void ofASubclassAppliesToTheMethodsItInherits() {
        assertThat(countsAfterCalling(NightlyService.class))
                .containsOnly(Map.entry("nightly.train_model", 1), Map.entry("nightly.cancellations", 1));
    }

    @Test
    void separatesMethodsOfTheSameNameInDifferentClasses() {
        assertThat(countsAfterCalling(TrainingService.class, NightlyService.class, ImportService.class)).containsOnly(
                Map.entry("training.train_model", 1),
                Map.entry("training.cancellations", 1),
                Map.entry("nightly.train_model", 1),
                Map.entry("nightly.cancellations", 1),
                Map.entry("import.train_model", 1)
        );
    }

    /** A bean whose class is unrelated to the other ones, but has a method of the same name. */
    @MetricNamespace("import")
    static class ImportService implements Training {
        @Override
        @Counted
        public void trainModel() {
        }

        @Override
        public void cancel() {
        }
    }

    @Test
    void stopsTheApplicationFromStartingWhenBlank() {
        contextWith(ServiceWithBlankNamespace.class).run(
                context -> assertThat(context).getFailure()
                        .hasMessageContaining("the @MetricNamespace of " + ServiceWithBlankNamespace.class + " is blank")
        );
    }

    /** A bean whose class has a namespace without text. */
    @MetricNamespace(" ")
    static class ServiceWithBlankNamespace extends PlainService {
    }

    private Map<String, Integer> countsAfterCalling(Class<?>... beanClasses) {
        Map<String, Integer> counts = new HashMap<>();
        contextWith(beanClasses).run(context -> {
            context.getBeansOfType(Training.class).values().forEach(this::callEachMethod);
            counts.putAll(countsByName(context.getBean(MeterRegistry.class)));
        });
        return counts;
    }

    private void callEachMethod(Training training) {
        assertThat(AopUtils.isAopProxy(training)).isTrue();
        assertThat(AopUtils.isCglibProxy(training)).isEqualTo(isClassProxied);
        training.trainModel();
        training.cancel();
    }

    private static Map<String, Integer> countsByName(MeterRegistry registry) {
        return registry.getMeters()
                .stream()
                .map(Counter.class::cast)
                .collect(toMap(counter -> counter.getId().getName(), counter -> (int) counter.count()));
    }

    private ApplicationContextRunner contextWith(Class<?>... beanClasses) {
        ApplicationContextRunner contextRunner = MetricsContextFactory.withRegistry()
                .withPropertyValues("spring.aop.proxy-target-class=" + isClassProxied);
        for (Class<?> beanClass : List.of(beanClasses)) {
            contextRunner = contextRunner.withBean(beanClass.getSimpleName(), beanClass);
        }
        return contextRunner;
    }

    /** The interface of the beans, for a proxy to implement. */
    interface Training {
        void trainModel();

        void cancel();
    }

    /** A bean whose class has no namespace. */
    static class PlainService implements Training {
        @Override
        @Counted
        public void trainModel() {
        }

        @Override
        @Counted("cancellations")
        public void cancel() {
        }
    }

    /** A bean whose class has a namespace. */
    @MetricNamespace("training")
    static class TrainingService implements Training {
        @Override
        @Counted
        public void trainModel() {
        }

        @Override
        @Counted("cancellations")
        public void cancel() {
        }
    }

    /** A bean that inherits its counted methods and its namespace. */
    static class InheritingService extends TrainingService {
    }

    /** A bean that inherits its counted methods, but has its own namespace. */
    @MetricNamespace("nightly")
    static class NightlyService extends TrainingService {
    }
}
