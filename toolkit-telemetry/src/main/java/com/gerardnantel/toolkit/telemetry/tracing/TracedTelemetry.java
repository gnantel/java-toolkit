package com.gerardnantel.toolkit.telemetry.tracing;

import static org.apache.commons.lang3.StringUtils.defaultIfBlank;

import com.gerardnantel.toolkit.telemetry.interception.CallRecorder;
import com.gerardnantel.toolkit.telemetry.interception.MethodRecorder;
import com.gerardnantel.toolkit.telemetry.interception.CallTelemetry;
import com.gerardnantel.toolkit.telemetry.interception.CompletedCall;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.Tracer.SpanInScope;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Runs the calls of {@link Traced} methods in spans. A started span is ended even when making it current or describing the call fails. Only
 * that of a stage that never reports its completion stays open.
 */
final class TracedTelemetry implements CallTelemetry<Traced> {
    private final Supplier<Tracer> tracer;

    TracedTelemetry(Supplier<Tracer> tracer) {
        this.tracer = tracer;
    }

    @Override
    public Class<Traced> annotationType() {
        return Traced.class;
    }

    @Override
    public List<String> tagsOf(Traced traced) {
        return List.of(traced.tags());
    }

    @Override
    public boolean awaitsCompletion() {
        return true;
    }

    @Override
    public MethodRecorder createRecorder(Traced traced, Method method, Class<?> beanClass, Set<String> tagKeys) {
        String name = defaultIfBlank(traced.value(), defaultName(method));
        return () -> startSpan(tracer.get(), name);
    }

    private static String defaultName(Method method) {
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }

    private static CurrentSpan startSpan(Tracer tracer, String name) {
        Span span = tracer.nextSpan().name(name).start();
        try {
            return new CurrentSpan(span, tracer.withSpan(span));
        } catch (RuntimeException | Error e) {
            span.end();
            throw e;
        }
    }

    /** The span of a call in progress, which is current until the call is recorded or its stage is awaited. */
    private record CurrentSpan(Span span, SpanInScope scope) implements CallRecorder {
        @Override
        public void record(CompletedCall call) {
            try {
                scope.close();
            } finally {
                new DetachedSpan(span).record(call);
            }
        }

        @Override
        public CallRecorder detachFromThread() {
            try {
                scope.close();
                return new DetachedSpan(span);
            } catch (RuntimeException | Error e) {
                span.end();
                throw e;
            }
        }
    }

    /** The span of a call that is no longer current. */
    private record DetachedSpan(Span span) implements CallRecorder {
        @Override
        public void record(CompletedCall call) {
            try {
                call.failure().ifPresent(span::error);
                call.tags().forEach(tag -> tag.value().ifPresent(value -> span.tag(tag.key(), value)));
            } finally {
                span.end();
            }
        }
    }
}
