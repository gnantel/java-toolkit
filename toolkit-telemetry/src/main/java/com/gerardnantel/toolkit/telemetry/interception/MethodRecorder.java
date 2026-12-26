package com.gerardnantel.toolkit.telemetry.interception;

/** Records the calls of one method, each with a {@link CallRecorder}. Concurrent calls share it. */
public interface MethodRecorder {

    /**
     * Starts recording one call, on its thread and right before it. The returned recorder, or the one it
     * {@linkplain CallRecorder#detachFromThread() detaches}, then records exactly once, when the call has ended. An exception thrown here
     * is logged, and the call goes on without being recorded.
     */
    CallRecorder start();
}
