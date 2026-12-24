package com.gerardnantel.toolkit.telemetry.interception;

import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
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
    private final CallRecorder recorder;
    private final List<TagReader> readersBeforeCall;
    private final List<TagReader> readersAfterCall;
    private final AtomicBoolean hasWarned = new AtomicBoolean();

    PreparedMethod(Method method, CallRecorder recorder, List<TagReader> tagReaders) {
        this.method = method;
        this.recorder = recorder;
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
        Object returnValue;
        try {
            returnValue = invocation.proceed();
        } catch (Throwable failure) {
            record(tagsBeforeCall, CallTag.readAll(readersAfterCall, target, arguments, null), true);
            throw failure;
        }
        record(tagsBeforeCall, CallTag.readAll(readersAfterCall, target, arguments, returnValue), false);
        return returnValue;
    }

    private void record(List<CallTag> tagsBeforeCall, List<CallTag> tagsAfterCall, boolean hasFailed) {
        try {
            List<CallTag> tags = Stream.concat(tagsBeforeCall.stream(), tagsAfterCall.stream()).toList();
            recorder.record(new CompletedCall(tags, hasFailed));
        } catch (Throwable e) {
            logFailure(e);
        }
    }

    private void logFailure(Throwable failure) {
        Level level = hasWarned.getAndSet(true) ? Level.DEBUG : Level.WARN;
        LOGGER.log(level, "Cannot record a call of {}", method, failure);
    }
}
