package com.gerardnantel.toolkit.telemetry.interception;

import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aopalliance.intercept.MethodInvocation;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

/**
 * An annotated method whose tags are ready to be read. Recording a call never changes what the call returns or throws.
 *
 * <p>
 * The caller of an asynchronous method gets the very stage that the method returned, not the one that recording derives from it. A derived
 * stage wouldn't pass on a cancellation, could have another class than the method declares, and would wrap the exception that callbacks
 * see. The price is that a {@link java.util.concurrent.CompletableFuture} runs callbacks that the caller adds before it runs the recording.
 */
final class PreparedMethod {
    private static final Logger LOGGER = LogManager.getLogger(PreparedMethod.class);

    private final Method method;
    private final MethodRecorder methodRecorder;
    private final boolean isStageAwaited;
    private final List<TagReader> readersBeforeCall;
    private final List<TagReader> readersAfterCall;
    private final AtomicBoolean hasWarned = new AtomicBoolean();

    PreparedMethod(Method method, MethodRecorder methodRecorder, boolean isStageAwaited, List<TagReader> tagReaders) {
        this.method = method;
        this.methodRecorder = methodRecorder;
        this.isStageAwaited = isStageAwaited;
        Map<Boolean, List<TagReader>> readersByTiming = tagReaders.stream()
                .collect(Collectors.partitioningBy(TagReader::isReadAfterCall));
        this.readersBeforeCall = readersByTiming.get(false);
        this.readersAfterCall = readersByTiming.get(true);
    }

    @Nullable
    Object callAndRecord(MethodInvocation invocation, Object target) throws Throwable {
        StartedCall call = startCall(target, invocation.getArguments());
        Object returnValue;
        try {
            returnValue = invocation.proceed();
        } catch (Throwable failure) {
            recordEnd(call, null, failure);
            throw failure;
        }
        if (isStageAwaited && returnValue instanceof CompletionStage<?> stage) {
            recordOnCompletion(call, stage);
        } else {
            recordEnd(call, returnValue, null);
        }
        return returnValue;
    }

    private StartedCall startCall(Object target, @Nullable Object[] arguments) {
        List<CallTag> tagsBeforeCall = CallTag.readAll(readersBeforeCall, target, arguments, null);
        CallRecorder callRecorder = startRecording();
        return new StartedCall(tagsBeforeCall, tagsAfterCallReader(target, arguments), callRecorder, System.nanoTime());
    }

    private CallRecorder startRecording() {
        try {
            return methodRecorder.start();
        } catch (Throwable e) {
            logFailure(e);
            return call -> {
            };
        }
    }

    private Function<@Nullable Object, List<CallTag>> tagsAfterCallReader(Object target, @Nullable Object[] arguments) {
        if (readersAfterCall.isEmpty()) {
            // Doesn't refer to the arguments, which a long asynchronous call would otherwise keep in memory for nothing.
            return returnValue -> List.of();
        }
        return returnValue -> CallTag.readAll(readersAfterCall, target, arguments, returnValue);
    }

    private void recordEnd(StartedCall call, @Nullable Object returnValue, @Nullable Throwable failure) {
        Duration duration = Duration.ofNanos(System.nanoTime() - call.startNanos());
        List<CallTag> tagsAfterCall = call.readTagsAfterCall().apply(returnValue);
        try {
            List<CallTag> tags = Stream.concat(call.tagsBeforeCall().stream(), tagsAfterCall.stream()).toList();
            call.callRecorder().record(new CompletedCall(tags, Optional.ofNullable(failure), duration));
        } catch (Throwable e) {
            logFailure(e);
        }
    }

    private void recordOnCompletion(StartedCall call, CompletionStage<?> stage) {
        try {
            StartedCall detachedCall = call.detachFromThread();
            stage.whenComplete((value, failure) -> recordEnd(detachedCall, value, originalFailure(failure)));
        } catch (Throwable e) {
            logFailure(e);
        }
    }

    private static @Nullable Throwable originalFailure(@Nullable Throwable failure) {
        return failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
    }

    private void logFailure(Throwable failure) {
        Level level = hasWarned.getAndSet(true) ? Level.DEBUG : Level.WARN;
        LOGGER.log(level, "Cannot record a call of {}", method, failure);
    }

    /** A call in progress, whose end can be recorded on another thread. */
    private record StartedCall(
            List<CallTag> tagsBeforeCall,
            Function<@Nullable Object, List<CallTag>> readTagsAfterCall,
            CallRecorder callRecorder,
            long startNanos
    ) {
        private StartedCall detachFromThread() {
            return new StartedCall(tagsBeforeCall, readTagsAfterCall, callRecorder.detachFromThread(), startNanos);
        }
    }
}
