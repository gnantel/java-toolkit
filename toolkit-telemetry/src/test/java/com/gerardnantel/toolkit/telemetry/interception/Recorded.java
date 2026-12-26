package com.gerardnantel.toolkit.telemetry.interception;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** Marks the methods that {@link RecordingTelemetry} records, with their tags. */
@Retention(RetentionPolicy.RUNTIME)
@interface Recorded {
    String[] value() default {};
}
