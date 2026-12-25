package com.gerardnantel.toolkit.telemetry.metrics;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;

import com.gerardnantel.toolkit.telemetry.interception.CallRecorder;
import com.gerardnantel.toolkit.telemetry.interception.CallTag;
import com.gerardnantel.toolkit.telemetry.interception.CallTelemetry;
import com.gerardnantel.toolkit.telemetry.interception.CompletedCall;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What the metric annotations have in common. Prometheus needs the same tag keys on every series of a metric, so a tag without a value is
 * recorded with a placeholder, and the error tag is there for successful calls too.
 */
abstract class MetricTelemetry<A extends Annotation> implements CallTelemetry<A> {
    private static final String ERROR_KEY = "error";
    private static final String NO_VALUE = "none";

    private final Supplier<MeterRegistry> meterRegistry;

    MetricTelemetry(Supplier<MeterRegistry> meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Override
    public final boolean awaitsCompletion() {
        return true;
    }

    @Override
    public final CallRecorder createRecorder(A annotation, Method method, Class<?> beanClass, Set<String> tagKeys) {
        requireSingleMetric(method);
        requireNoErrorKey(tagKeys);
        String name = metricNameOf(annotation, method, beanClass);
        return call -> recordInMetric(call, meterRegistry.get(), name, meterTags(call));
    }

    private static void requireSingleMetric(Method method) {
        if (method.isAnnotationPresent(Timed.class) && method.isAnnotationPresent(Counted.class)) {
            throw newIllegalArgument("@Timed and @Counted can't be combined on a method. Keep @Timed, which counts the calls too");
        }
    }

    private static void requireNoErrorKey(Set<String> tagKeys) {
        if (tagKeys.contains(ERROR_KEY)) {
            throw newIllegalArgument("the key \"{}\" is reserved", ERROR_KEY);
        }
    }

    abstract String metricNameOf(A annotation, Method method, Class<?> beanClass);

    abstract void recordInMetric(CompletedCall call, MeterRegistry registry, String name, Tags tags);

    private static Tags meterTags(CompletedCall call) {
        return Tags.of(call.tags().stream().map(MetricTelemetry::meterTag).toList())
                .and(ERROR_KEY, Boolean.toString(call.hasFailed()));
    }

    private static Tag meterTag(CallTag tag) {
        return Tag.of(tag.key(), tag.value().orElse(NO_VALUE));
    }
}
