package com.gerardnantel.toolkit.telemetry.interception;

import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aopalliance.intercept.MethodInvocation;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

/** An annotated method whose tags are ready to be read. Recording a call never changes what the call returns or throws. */
final class PreparedMethod {
    private static final Logger LOGGER = LogManager.getLogger(PreparedMethod.class);

    private final Method method;
    private final MethodRecorder methodRecorder;
    private final List<TagReader> readersBeforeCall;
    private final List<TagReader> readersAfterCall;
    private final AtomicBoolean hasWarned = new AtomicBoolean();

    PreparedMethod(Method method, MethodRecorder methodRecorder, List<TagReader> tagReaders) {
        this.method = method;
        this.methodRecorder = methodRecorder;
        Map<Boolean, List<TagReader>> readersByTiming = tagReaders.stream()
                .collect(Collectors.partitioningBy(TagReader::isReadAfterCall));
        this.readersBeforeCall = readersByTiming.get(false);
        this.readersAfterCall = readersByTiming.get(true);
    }

    @Nullable
    Object callAndRecord(MethodInvocation invocation, Object target) throws Throwable {
        @Nullable
        Object[] arguments = invocation.getArguments();
        List<CallTag> tagsBeforeCall = CallTag.readAll(readersBeforeCall, target, arguments, null);
        CallRecorder callRecorder = startRecording();
        Object returnValue;
        long startNanos = System.nanoTime();
        try {
            returnValue = invocation.proceed();
        } catch (Throwable failure) {
            Duration duration = elapsedSince(startNanos);
            List<CallTag> tagsAfterCall = CallTag.readAll(readersAfterCall, target, arguments, null);
            record(callRecorder, tagsBeforeCall, tagsAfterCall, Optional.of(failure), duration);
            throw failure;
        }
        Duration duration = elapsedSince(startNanos);
        List<CallTag> tagsAfterCall = CallTag.readAll(readersAfterCall, target, arguments, returnValue);
        record(callRecorder, tagsBeforeCall, tagsAfterCall, Optional.empty(), duration);
        return returnValue;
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

    private void logFailure(Throwable failure) {
        Level level = hasWarned.getAndSet(true) ? Level.DEBUG : Level.WARN;
        LOGGER.log(level, "Cannot record a call of {}", method, failure);
    }

    private static Duration elapsedSince(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos);
    }

    private void record(
            CallRecorder callRecorder,
            List<CallTag> tagsBeforeCall,
            List<CallTag> tagsAfterCall,
            Optional<Throwable> failure,
            Duration duration
    ) {
        try {
            List<CallTag> tags = Stream.concat(tagsBeforeCall.stream(), tagsAfterCall.stream()).toList();
            callRecorder.record(new CompletedCall(tags, failure, duration));
        } catch (Throwable e) {
            logFailure(e);
        }
    }
}
