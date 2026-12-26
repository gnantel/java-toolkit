package com.gerardnantel.toolkit.telemetry.interception;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;

/** Tests what a telemetry gets to record of a method that returns a stage. */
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

    @Test
    void awaitsAStageThatOnlyTheBeansClassDeclares() {
        proxiedWorker().runGeneric(work);
        assertThat(telemetry.calls()).isEmpty();

        work.complete("done");
        assertThat(telemetry.calls()).hasSize(1);
    }

    @Test
    void awaitsAStageThatIsNotTheFirstBoundOfTheReturnType() {
        RunnableStage runnableStage = new RunnableStage();

        proxiedWorker().runBounded(runnableStage);
        assertThat(telemetry.calls()).isEmpty();

        runnableStage.complete("done");
        assertThat(telemetry.calls()).hasSize(1);
    }

    @Test
    void awaitsAStageThatOnlyTheInterfaceOfAGeneratedClientDeclares() {
        AsyncClient client = (AsyncClient) Proxy.newProxyInstance(
                AsyncClient.class.getClassLoader(),
                new Class<?>[] {UntypedClient.class, AsyncClient.class},
                (proxy, method, arguments) -> work
        );
        IllegalStateException failure = new IllegalStateException("broken");

        ((AsyncClient) recordingProxyOf(client, false)).call();
        assertThat(telemetry.calls()).isEmpty();

        work.completeExceptionally(failure);
        assertRecordedFailure(failure);
    }

    /** An interface without the annotation that says less about the same method. */
    interface UntypedClient {
        Object call();
    }

    /** An interface whose method returns whatever type a client chooses. */
    interface GenericClient<T> {
        @Recorded
        T call();
    }

    /** A client with an asynchronous method, which a generated class implements without its type argument. */
    interface AsyncClient extends GenericClient<CompletionStage<String>> {
    }

    /** A stage that is something else too. */
    private static final class RunnableStage extends CompletableFuture<String> implements Runnable {
        @Override
        public void run() {
        }
    }

    private void assertRecordedFailure(Throwable failure) {
        assertThat(telemetry.calls()).singleElement()
                .satisfies(call -> assertThat(call.failure()).containsSame(failure));
    }

    private Worker proxiedWorker() {
        return (Worker) recordingProxyOf(new Worker(), true);
    }

    private Object recordingProxyOf(Object target, boolean isClassProxied) {
        ProxyFactory proxyFactory = new ProxyFactory(target);
        proxyFactory.setProxyTargetClass(isClassProxied);
        proxyFactory.addAdvisor(CallAdvisorFactory.create(telemetry, 0));
        return proxyFactory.getProxy();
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
