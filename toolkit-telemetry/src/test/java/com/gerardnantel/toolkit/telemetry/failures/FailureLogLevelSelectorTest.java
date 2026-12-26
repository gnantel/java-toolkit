package com.gerardnantel.toolkit.telemetry.failures;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;
import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

/** Tests that only one of many concurrent failures is a warning. */
class FailureLogLevelSelectorTest {
    @Test
    void warnsOnceAboutConcurrentFailures() {
        FailureLogLevelSelector failureLogLevelSelector = new FailureLogLevelSelector();

        List<Level> levels = IntStream.range(0, 10_000).parallel().mapToObj(failure -> failureLogLevelSelector.next()).toList();

        assertThat(levels).containsOnly(Level.WARN, Level.DEBUG).containsOnlyOnce(Level.WARN);
    }
}
