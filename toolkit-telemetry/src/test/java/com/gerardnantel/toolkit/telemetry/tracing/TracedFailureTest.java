package com.gerardnantel.toolkit.telemetry.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.Tracer.SpanInScope;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests that a failure of tracing doesn't reach the caller and leaves no span open. */
class TracedFailureTest {
    private final Tracer tracer = mock(Tracer.class);
    private final Span span = mock(Span.class, RETURNS_SELF);
    private final SpanInScope scope = mock(SpanInScope.class);

    @BeforeEach
    void stubTracer() {
        when(tracer.nextSpan()).thenReturn(span);
        when(tracer.withSpan(any())).thenReturn(scope);
    }

    @Test
    void leavesOutATagThatCannotBeRead() {
        TracedContextFactory.withRecordingTracer().withBean(Greeter.class).run(context -> {
            assertThat(context.getBean(Greeter.class).greetInAMood("ada")).isEqualTo("Hello ada");
            assertThat(context.getBean(RecordedSpans.class).all()).singleElement()
                    .satisfies(recorded -> assertThat(recorded.getAttributes().isEmpty()).isTrue());
        });
    }

    @Test
    void makesTheCallWithoutASpanWhenNoneCanBeCreated() {
        when(tracer.nextSpan()).thenThrow(new IllegalStateException("tracer failed"));

        assertCallsAreUnaffected();
    }

    @Test
    void endsASpanThatCannotBeMadeCurrent() {
        when(tracer.withSpan(any())).thenThrow(new IllegalStateException("scope failed"));

        assertCallsAreUnaffected();
        verify(span).end();
    }

    @Test
    void endsASpanThatCannotBeDescribed() {
        when(span.tag(anyString(), anyString())).thenThrow(new IllegalStateException("attribute failed"));

        assertCallsAreUnaffected();
        verify(scope).close();
        verify(span).end();
    }

    @Test
    void endsASpanWhoseScopeCannotBeClosed() {
        doThrow(new IllegalStateException("closing failed")).when(scope).close();

        assertCallsAreUnaffected();
        verify(span).end();
    }

    @Test
    void endsASpanWhoseScopeCannotBeClosedWhenAStageIsReturned() {
        doThrow(new IllegalStateException("closing failed")).when(scope).close();
        CompletableFuture<String> greeting = new CompletableFuture<>();

        TracedContextFactory.withoutTracer()
                .withBean(Tracer.class, () -> tracer)
                .withBean(Greeter.class)
                .run(context -> assertThat(context.getBean(Greeter.class).greetLater(greeting)).isSameAs(greeting));
        verify(span).end();
    }

    private void assertCallsAreUnaffected() {
        TracedContextFactory.withoutTracer()
                .withBean(Tracer.class, () -> tracer)
                .withBean(Greeter.class)
                .run(context -> assertThat(context.getBean(Greeter.class).greet("ada")).isEqualTo("Hello ada"));
    }

    @Test
    void rethrowsTheExceptionOfACallWhoseSpanFails() {
        IllegalStateException failure = new IllegalStateException("method failed");
        when(span.error(any())).thenThrow(new IllegalStateException("error failed"));

        TracedContextFactory.withoutTracer().withBean(Tracer.class, () -> tracer).withBean(Greeter.class).run(context -> {
            Throwable thrown = catchThrowable(() -> context.getBean(Greeter.class).fail(failure));
            assertThat(thrown).isSameAs(failure).hasNoSuppressedExceptions();
        });
        verify(span).end();
    }

    /** A bean with traced methods, one of which has a tag method that throws. */
    static class Greeter {
        @Traced(tags = "name={name}")
        public String greet(String name) {
            return "Hello " + name;
        }

        @Traced
        public CompletableFuture<String> greetLater(CompletableFuture<String> greeting) {
            return greeting;
        }

        @Traced(tags = "mood={this.mood()}")
        public String greetInAMood(String name) {
            return "Hello " + name;
        }

        @SuppressWarnings("unused")
        private String mood() {
            throw new IllegalStateException("tag failed");
        }

        @Traced
        public void fail(RuntimeException failure) {
            throw failure;
        }
    }
}
