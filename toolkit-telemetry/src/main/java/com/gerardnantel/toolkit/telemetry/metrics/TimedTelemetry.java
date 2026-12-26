package com.gerardnantel.toolkit.telemetry.metrics;

import com.gerardnantel.toolkit.telemetry.interception.CompletedCall;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;

/**
 * Records the calls of {@link Timed} methods in timers. The suffix keeps an unnamed timer apart from an unnamed counter of a method with
 * the same name, because Micrometer rejects a timer and a counter that share a name.
 */
final class TimedTelemetry extends MetricTelemetry<Timed> {
    private static final String DEFAULT_NAME_SUFFIX = "_duration";

    TimedTelemetry(Supplier<MeterRegistry> meterRegistry) {
        super(meterRegistry);
    }

    @Override
    public Class<Timed> annotationType() {
        return Timed.class;
    }

    @Override
    public List<String> tagsOf(Timed timed) {
        return List.of(timed.tags());
    }

    @Override
    String metricNameOf(Timed timed, Method method, Class<?> beanClass) {
        return MetricNameResolver.nameOf(timed.value(), method, DEFAULT_NAME_SUFFIX, beanClass);
    }

    @Override
    void recordInMetric(CompletedCall call, MeterRegistry registry, String name, Tags tags) {
        registry.timer(name, tags).record(call.duration());
    }
}
