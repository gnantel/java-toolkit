package com.gerardnantel.toolkit.telemetry.metrics;

import com.gerardnantel.toolkit.telemetry.interception.CompletedCall;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;

/** Increments the counters of {@link Counted} methods. */
final class CountedTelemetry extends MetricTelemetry<Counted> {

    CountedTelemetry(Supplier<MeterRegistry> meterRegistry) {
        super(meterRegistry);
    }

    @Override
    public Class<Counted> annotationType() {
        return Counted.class;
    }

    @Override
    public List<String> tagsOf(Counted counted) {
        return List.of(counted.tags());
    }

    @Override
    String metricNameOf(Counted counted, Method method, Class<?> beanClass) {
        return MetricNameResolver.nameOf(counted.value(), method, "", beanClass);
    }

    @Override
    void recordInMetric(CompletedCall call, MeterRegistry registry, String name, Tags tags) {
        registry.counter(name, tags).increment();
    }
}
