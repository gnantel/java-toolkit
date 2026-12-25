package com.gerardnantel.toolkit.telemetry.metrics;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;
import static org.apache.commons.lang3.StringUtils.splitByCharacterTypeCamelCase;

import com.gerardnantel.toolkit.telemetry.interception.CallRecorder;
import com.gerardnantel.toolkit.telemetry.interception.CallTag;
import com.gerardnantel.toolkit.telemetry.interception.CallTelemetry;
import com.gerardnantel.toolkit.telemetry.interception.CompletedCall;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Increments the counters of {@link Counted} methods. Prometheus needs the same tag keys on every series of a metric, so a tag without a
 * value is recorded with a placeholder, and the error tag is there for successful calls too.
 */
final class CountedTelemetry implements CallTelemetry<Counted> {
    private static final String ERROR_KEY = "error";
    private static final String NO_VALUE = "none";

    private final Supplier<MeterRegistry> meterRegistry;

    CountedTelemetry(Supplier<MeterRegistry> meterRegistry) {
        this.meterRegistry = meterRegistry;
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
    public CallRecorder createRecorder(Counted counted, Method method, Set<String> tagKeys) {
        if (tagKeys.contains(ERROR_KEY)) {
            throw newIllegalArgument("the key \"{}\" is reserved", ERROR_KEY);
        }
        String name = defaultIfBlank(counted.value(), defaultName(method));
        return call -> meterRegistry.get().counter(name, meterTags(call)).increment();
    }

    private static String defaultName(Method method) {
        String snakeCaseName = String.join("_", splitByCharacterTypeCamelCase(method.getName())).replaceAll("_+", "_");
        return snakeCaseName.toLowerCase(Locale.ROOT) + "_total";
    }

    private static Tags meterTags(CompletedCall call) {
        return Tags.of(call.tags().stream().map(CountedTelemetry::meterTag).toList())
                .and(ERROR_KEY, Boolean.toString(call.hasFailed()));
    }

    private static Tag meterTag(CallTag tag) {
        return Tag.of(tag.key(), tag.value().orElse(NO_VALUE));
    }
}
