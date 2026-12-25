package com.gerardnantel.toolkit.telemetry.interception;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * A call that has ended, with the value of each of its tags.
 *
 * @param failure
 *            what the method threw, or empty if it returned
 * @param duration
 *            how long the method took, without the time spent on reading tags
 */
public record CompletedCall(List<CallTag> tags, Optional<Throwable> failure, Duration duration) {

    /** Whether the method threw. */
    public boolean hasFailed() {
        return failure.isPresent();
    }
}
