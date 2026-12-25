package com.gerardnantel.toolkit.telemetry.metrics;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;

/** Reads the counters named {@code jobs} of a registry as text such as <code>jobs{error=false, status=done}</code>, with its count. */
final class RecordedCounts {
    private RecordedCounts() {
    }

    static Map<String, Integer> ofJobs(MeterRegistry registry) {
        return registry.find("jobs").counters().stream().collect(toMap(RecordedCounts::describe, counter -> (int) counter.count()));
    }

    private static String describe(Counter counter) {
        return counter.getId()
                .getTags()
                .stream()
                .map(tag -> tag.getKey() + "=" + tag.getValue())
                .collect(joining(", ", counter.getId().getName() + "{", "}"));
    }
}
