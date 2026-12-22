package com.gerardnantel.toolkit.log4j2.operation;

import java.time.Clock;
import java.util.OptionalLong;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Logger;

/** The settings an {@link OperationLoggerBuilder} hands to the logger it builds. */
record OperationSettings(
        Logger logger, String operation, long logInterval, OptionalLong totalSteps,
        Level failureLevel, Clock clock
) {
}
