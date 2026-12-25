package com.gerardnantel.toolkit.telemetry.interception;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;

/** Tests what a telemetry that awaits stages gets to record. */
class AwaitedStageTest {
    private final RecordingTelemetry telemetry = new RecordingTelemetry();
    private final CompletableFuture<String> work = new CompletableFuture<>();

    @Test
    void recordsTheExceptionInsideACompletionException() {
        IllegalStateException failure = new IllegalStateException("broken");

        proxiedWorker().run(work.thenApply(String::trim));
        work.completeExceptionally(failure);

        assertRecordedFailure(failure);
    }

    @Test
    void recordsTheExceptionThatTheStageFailsWith() {
        IllegalStateException failure = new IllegalStateException("broken", new IllegalArgumentException("cause"));

        proxiedWorker().run(work);
        work.completeExceptionally(failure);

        assertRecordedFailure(failure);
    }

    private void assertRecordedFailure(Throwable failure) {
        assertThat(telemetry.calls).singleElement()
                .satisfies(call -> assertThat(call.failure()).containsSame(failure));
    }

    @Test
    void awaitsAStageThatOnlyTheBeansClassDeclares() {
        proxiedWorker().runGeneric(work);
        assertThat(telemetry.calls).isEmpty();

        work.complete("done");
        assertThat(telemetry.calls).hasSize(1);
    }

    @Test
    void awaitsAStageThatIsNotTheFirstBoundOfTheReturnType() {
        RunnableStage runnableStage = new RunnableStage();

        proxiedWorker().runBounded(runnableStage);
        assertThat(telemetry.calls).isEmpty();

        runnableStage.complete("done");
        assertThat(telemetry.calls).hasSize(1);
    }

    /** A stage that is something else too. */
    private static final class RunnableStage extends CompletableFuture<String> implements Runnable {
        @Override
        public void run() {
        }
    }

    private Worker proxiedWorker() {
        ProxyFactory proxyFactory = new ProxyFactory(new Worker());
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvisor(CallAdvisors.create(telemetry, 0));
        return (Worker) proxyFactory.getProxy();
    }

    /** Marks the methods to record. */
    @Retention(RetentionPolicy.RUNTIME)
    @interface Recorded {
    }

    /** Keeps the calls that have ended. */
    private static final class RecordingTelemetry implements CallTelemetry<Recorded> {
        private final List<CompletedCall> calls = new ArrayList<>();

        @Override
        public Class<Recorded> annotationType() {
            return Recorded.class;
        }

        @Override
        public List<String> tagsOf(Recorded annotation) {
            return List.of();
        }

        @Override
        public boolean awaitsCompletion() {
            return true;
        }

        @Override
        public CallRecorder createRecorder(Recorded annotation, Method method, Class<?> beanClass, Set<String> tagKeys) {
            return calls::add;
        }
    }

    /** A class whose method returns whatever type its subclass chooses. */
    static class GenericWorker<T> {
        @Recorded
        public T runGeneric(T work) {
            return work;
        }
    }

    /** A class with recorded asynchronous methods. */
    static class Worker extends GenericWorker<CompletableFuture<String>> {
        @Recorded
        public CompletionStage<String> run(CompletionStage<String> work) {
            return work;
        }

        @Recorded
        public <T extends Runnable & CompletionStage<String>> T runBounded(T work) {
            return work;
        }
    }
}
