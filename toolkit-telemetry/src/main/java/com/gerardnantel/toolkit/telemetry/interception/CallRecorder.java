package com.gerardnantel.toolkit.telemetry.interception;

import java.util.concurrent.CompletionStage;

/**
 * Records a call that has ended. One that has nothing to do before the call can record every call of a method, so it is a
 * {@link MethodRecorder} too, and concurrent calls then share it.
 */
@FunctionalInterface
public interface CallRecorder extends MethodRecorder {

    /**
     * Records a call that has ended. A call of a method that is declared to return a {@link CompletionStage} ends when the stage completes,
     * rather than when the method returns. The stage decides on which thread the call is then recorded: usually the one that completes it,
     * or the calling thread if it is already complete. An exception thrown here is logged and doesn't reach the method's caller.
     */
    void record(CompletedCall call);

    /**
     * Gives up what is bound to the calling thread when the method has returned a stage, whose completion can be recorded on another
     * thread. It is called on the calling thread, before the stage is awaited, and only for a stage that is. An exception thrown here is
     * logged, and the call is then not recorded.
     *
     * @return the recorder to use when the stage completes
     */
    default CallRecorder detachFromThread() {
        return this;
    }

    @Override
    default CallRecorder start() {
        return this;
    }
}
