package com.gerardnantel.toolkit.telemetry.metrics;

import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Statistic;
import java.util.Map;
import java.util.stream.StreamSupport;

/**
 * Reads the counters and timers named {@code jobs} of a registry as text such as <code>jobs{error=false, status=done}</code>, with its
 * count.
 */
final class RecordedCountReader {
    private RecordedCountReader() {
    }

    static Map<String, Integer> ofJobs(MeterRegistry registry) {
        return registry.find("jobs").meters().stream().collect(toMap(RecordedCountReader::describe, RecordedCountReader::count));
    }

    private static String describe(Meter meter) {
        return meter.getId()
                .getTags()
                .stream()
                .map(tag -> tag.getKey() + "=" + tag.getValue())
                .collect(joining(", ", meter.getId().getName() + "{", "}"));
    }

    private static int count(Meter meter) {
        return StreamSupport.stream(meter.measure().spliterator(), false)
                .filter(measurement -> measurement.getStatistic() == Statistic.COUNT)
                .mapToInt(measurement -> (int) measurement.getValue())
                .sum();
    }
}
