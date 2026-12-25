package com.gerardnantel.toolkit.telemetry.interception;

/** Records the calls of one method. Concurrent calls share it. */
@FunctionalInterface
public interface CallRecorder {

    /** Records a call that returned or threw. An exception thrown here is logged and doesn't reach the method's caller. */
    void record(CompletedCall call);
}
