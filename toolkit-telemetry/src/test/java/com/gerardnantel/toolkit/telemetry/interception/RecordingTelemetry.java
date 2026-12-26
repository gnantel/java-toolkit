package com.gerardnantel.toolkit.telemetry.interception;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Keeps the calls of {@link Recorded} methods that have ended. */
final class RecordingTelemetry implements CallTelemetry<Recorded> {
    private final List<CompletedCall> calls = new ArrayList<>();

    List<CompletedCall> calls() {
        return calls;
    }

    @Override
    public Class<Recorded> annotationType() {
        return Recorded.class;
    }

    @Override
    public List<String> tagsOf(Recorded recorded) {
        return List.of(recorded.value());
    }

    @Override
    public CallRecorder createRecorder(Recorded recorded, Method method, Class<?> beanClass, Set<String> tagKeys) {
        return calls::add;
    }
}
