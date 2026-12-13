package com.gerardnantel.toolkit.log4j2.operation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.message.MapMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

/** Checks the structured events an operation logger sends through Log4j Core. */
class OperationLoggerTest {
    private static final String OPERATION = "import-orders";
    private static final Duration STEP_DURATION = Duration.ofMillis(100);

    private final ManualClock clock = new ManualClock();
    private CapturedEvents captured;

    @BeforeEach
    void captureEvents(TestInfo test) {
        captured = CapturedEvents.of(getClass().getName() + "." + test.getDisplayName());
    }

    @AfterEach
    void stopCapturing() {
        captured.detach();
    }

    @Test
    void logsStartWithTheTotalAtInfo() {
        newBuilder().totalSteps(4).build().start();

        assertThat(captured.events()).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(fieldsOf(event)).isEqualTo(expected("started", Map.of("total", 4L)));
        });
    }

    @Test
    void logsStartWithoutTotalWhenUnknown() {
        newBuilder().build().start();

        assertThat(fieldsOf(captured.events())).containsExactly(expected("started", Map.of()));
    }

    @Test
    void logsProgressAtEachIntervalWithTheTotal() {
        OperationLogger operationLogger = newBuilder().logInterval(2).totalSteps(5).build();
        operationLogger.start();

        reportSteps(operationLogger, 5);

        assertThat(fieldsOf(captured.events())).containsExactly(
                expected("started", Map.of("total", 5L)),
                expected("progress", Map.of("completed", 2L, "total", 5L, "percent", 40L, "elapsedMs", 200L)),
                expected("progress", Map.of("completed", 4L, "total", 5L, "percent", 80L, "elapsedMs", 400L))
        );
    }

    @Test
    void logsProgressAtEachIntervalWithoutTotal() {
        OperationLogger operationLogger = newBuilder().logInterval(2).build();
        operationLogger.start();

        reportSteps(operationLogger, 5);

        assertThat(fieldsOf(captured.events())).containsExactly(
                expected("started", Map.of()),
                expected("progress", Map.of("completed", 2L, "elapsedMs", 200L)),
                expected("progress", Map.of("completed", 4L, "elapsedMs", 400L))
        );
    }

    @Test
    void logsCompletionWithTheElapsedTimeAtInfo() {
        OperationLogger operationLogger = newBuilder().totalSteps(3).build();
        operationLogger.start();
        reportSteps(operationLogger, 3);

        operationLogger.complete();

        LogEvent completion = captured.events().getLast();
        assertThat(completion.getLevel()).isEqualTo(Level.INFO);
        assertThat(fieldsOf(completion)).isEqualTo(
                expected("completed", Map.of("completed", 3L, "total", 3L, "percent", 100L, "elapsedMs", 300L))
        );
    }

    @Test
    void logsAnEmptyOperationAsFullyComplete() {
        newBuilder().totalSteps(0).build().complete();

        assertThat(fieldsOf(captured.events())).containsExactly(
                expected("completed", Map.of("completed", 0L, "total", 0L, "percent", 100L, "elapsedMs", 0L))
        );
    }

    @Test
    void logsFailureAtErrorWithTheException() {
        OperationLogger operationLogger = newBuilder().totalSteps(4).build();
        operationLogger.start();
        reportSteps(operationLogger, 1);
        IllegalStateException failure = new IllegalStateException("store unavailable");

        operationLogger.fail(failure);

        LogEvent failed = captured.events().getLast();
        assertThat(failed.getLevel()).isEqualTo(Level.ERROR);
        assertThat(failed.getThrown()).isSameAs(failure);
        assertThat(fieldsOf(failed)).isEqualTo(
                expected("failed", Map.of("completed", 1L, "total", 4L, "percent", 25L, "elapsedMs", 100L))
        );
    }

    @Test
    void logsFailureAtTheConfiguredLevel() {
        IllegalStateException failure = new IllegalStateException("retrying");

        newBuilder().failureLevel(Level.WARN).build().fail(failure);

        assertThat(captured.events()).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getThrown()).isSameAs(failure);
        });
    }

    @Test
    void logsNothingWhenDisabled() {
        OperationLogger operationLogger = newBuilder().enabled(false).logInterval(1).build();

        operationLogger.start();
        operationLogger.reportProgress();
        operationLogger.complete();
        operationLogger.fail(new IllegalStateException());

        assertThat(captured.events()).isEmpty();
    }

    private OperationLoggerBuilder newBuilder() {
        return OperationLogger.builder(OPERATION).logger(captured.logger()).clock(clock);
    }

    private void reportSteps(OperationLogger operationLogger, int steps) {
        for (int step = 0; step < steps; step++) {
            clock.advance(STEP_DURATION);
            operationLogger.reportProgress();
        }
    }

    private static Map<String, Object> expected(String event, Map<String, Object> otherFields) {
        Map<String, Object> fields = new HashMap<>(otherFields);
        fields.put("event", event);
        fields.put("operation", OPERATION);
        return fields;
    }

    private static List<Map<String, Object>> fieldsOf(List<LogEvent> events) {
        return events.stream().map(OperationLoggerTest::fieldsOf).toList();
    }

    private static Map<String, Object> fieldsOf(LogEvent event) {
        return Map.copyOf(((MapMessage<?, ?>) event.getMessage()).getData());
    }
}
