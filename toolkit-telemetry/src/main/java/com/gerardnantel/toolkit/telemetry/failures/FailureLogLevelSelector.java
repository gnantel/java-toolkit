package com.gerardnantel.toolkit.telemetry.failures;

import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.Level;

/**
 * Selects the level at which to log a failure that can repeat on every call: a warning the first time and debug afterwards, so that it
 * doesn't flood the log. Each instance has its own first failure. Safe for use by concurrent calls.
 */
public final class FailureLogLevelSelector {
    private final AtomicBoolean hasWarned = new AtomicBoolean();

    /** The level for the failure that just happened, which counts as the first one if no other came before it. */
    public Level next() {
        return hasWarned.getAndSet(true) ? Level.DEBUG : Level.WARN;
    }
}
