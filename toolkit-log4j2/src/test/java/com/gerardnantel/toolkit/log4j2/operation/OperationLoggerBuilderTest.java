package com.gerardnantel.toolkit.log4j2.operation;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

/** Checks the operation logger settings the builder rejects. */
class OperationLoggerBuilderTest {
    private final OperationLoggerBuilder builder = OperationLogger.builder("import-orders");

    @Test
    void rejectsALogIntervalBelowOne() {
        assertThatIllegalArgumentException().isThrownBy(() -> builder.logInterval(0));
    }

    @Test
    void rejectsANegativeTotal() {
        assertThatIllegalArgumentException().isThrownBy(() -> builder.totalSteps(-1));
    }
}
