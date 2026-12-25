package com.gerardnantel.toolkit.telemetry.interception;

/**
 * Records a call that has ended. One that has nothing to do before the call can record every call of a method, so it is a
 * {@link MethodRecorder} too, and concurrent calls then share it.
 */
@FunctionalInterface
public interface CallRecorder extends MethodRecorder {

    /** Records a call that returned or threw. An exception thrown here is logged and doesn't reach the method's caller. */
    void record(CompletedCall call);

    @Override
    default CallRecorder start() {
        return this;
    }
}
