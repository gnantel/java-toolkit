package com.gerardnantel.toolkit.telemetry.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Spring contexts in which {@link Counted} and {@link Timed} are auto-configured. */
final class MetricsContext {
    private MetricsContext() {
    }

    static ApplicationContextRunner withoutRegistry() {
        return new ApplicationContextRunner().withConfiguration(
                AutoConfigurations.of(AopAutoConfiguration.class, MetricsAutoConfiguration.class)
        );
    }

    static ApplicationContextRunner withRegistry() {
        return withoutRegistry().withBean(SimpleMeterRegistry.class);
    }
}
