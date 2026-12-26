package com.gerardnantel.toolkit.telemetry.tracing;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration;
import org.springframework.boot.opentelemetry.autoconfigure.OpenTelemetrySdkAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Creates runners of Spring contexts in which {@link Traced} is auto-configured. */
final class TracedContextFactory {
    private TracedContextFactory() {
    }

    static ApplicationContextRunner withoutTracer() {
        return new ApplicationContextRunner().withConfiguration(
                AutoConfigurations.of(AopAutoConfiguration.class, TracedAutoConfiguration.class)
        );
    }

    static ApplicationContextRunner withRecordingTracer() {
        return withoutTracer().withConfiguration(
                AutoConfigurations.of(OpenTelemetrySdkAutoConfiguration.class, OpenTelemetryTracingAutoConfiguration.class)
        ).withPropertyValues("management.tracing.sampling.probability=1").withBean(RecordedSpans.class);
    }
}
