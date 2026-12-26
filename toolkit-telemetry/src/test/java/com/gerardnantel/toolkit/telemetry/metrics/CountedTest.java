package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;

/** Tests what is counted, on beans behind a proxy of their class and behind one of their interface. */
@ParameterizedClass
@ValueSource(booleans = {true, false})
class CountedTest {
    private final boolean isClassProxied;

    CountedTest(boolean isClassProxied) {
        this.isClassProxied = isClassProxied;
    }

    @Test
    void countsEachCallWithItsLiteralParameterFieldAndReturnTags() {
        assertThat(countsAfter(jobs -> {
            jobs.train("small", 1);
            jobs.train("small", 2);
            jobs.train("large", 3);
        })).containsOnly(
                Map.entry("jobs{error=false, model=small-model, owner=ada, region=eu, size=small}", 2),
                Map.entry("jobs{error=false, model=large-model, owner=ada, region=eu, size=large}", 1)
        );
    }

    @Test
    void readsFieldsBeforeOrAfterTheCall() {
        assertThat(countsAfter(Jobs::finish)).containsOnly(
                Map.entry("jobs{after=finished, before=idle, default=idle, error=false}", 1)
        );
    }

    @Test
    void readsTheTextOfATagBeforeTheCallChangesTheObject() {
        assertThat(countsAfter(jobs -> jobs.drain(new ArrayList<>(List.of("a"))))).containsOnly(
                Map.entry("jobs{after=[], before=[a], error=false}", 1)
        );
    }

    @Test
    void countsACallThatThrowsAndRethrowsItsException() {
        Exception failure = new Exception("broken");

        assertThat(countsAfter(jobs -> assertThat(catchThrowable(() -> jobs.fail(failure))).isSameAs(failure))).containsOnly(
                Map.entry("jobs{error=true, message=broken, result=none}", 1)
        );
    }

    @Test
    void countsATagWithoutAValueAsNone() {
        assertThat(countsAfter(jobs -> jobs.fetch(null))).containsOnly(Map.entry("jobs{error=false, id=none, result=none}", 1));
    }

    @Test
    void countsACallMadeThroughAGenericInterfaceMethod() {
        assertThat(countsAfter(jobs -> jobs.accept("text"))).containsOnly(Map.entry("jobs{error=false, length=4}", 1));
    }

    @Test
    void ignoresMethodsWithoutTheAnnotation() {
        assertThat(countsAfter(Jobs::ignored)).isEmpty();
    }

    @Test
    void countsACallOfAMethodThatIsAnnotatedOnTheInterface() {
        assertThat(countsAfter(Jobs::annotatedOnTheInterface)).containsOnly(Map.entry("jobs{error=false}", 1));
    }

    private Map<String, Integer> countsAfter(Consumer<Jobs> calls) {
        List<Map<String, Integer>> counts = new ArrayList<>();
        MetricsContext.withRegistry()
                .withBean(CountedJobs.class)
                .withPropertyValues("spring.aop.proxy-target-class=" + isClassProxied)
                .run(context -> {
                    Jobs jobs = context.getBean(Jobs.class);
                    assertThat(AopUtils.isCglibProxy(jobs)).isEqualTo(isClassProxied);
                    assertThat(AopUtils.isAopProxy(jobs)).isTrue();
                    calls.accept(jobs);
                    counts.add(RecordedCounts.ofJobs(context.getBean(MeterRegistry.class)));
                });
        return counts.getFirst();
    }

    /** The interface of a bean, which has a generic parent so that the compiler generates a bridge method. */
    interface Jobs extends Consumer<String> {
        Result train(String size, int epochs);

        void finish();

        void drain(List<String> items);

        String fail(Exception failure) throws Exception;

        @Nullable
        String fetch(@Nullable String id);

        void ignored();

        @Counted("jobs")
        default void annotatedOnTheInterface() {
        }
    }

    /** What a job returns. */
    record Result(String model) {
    }

    /** A bean with counted methods. */
    @SuppressWarnings("unused")
    static class CountedJobs implements Jobs {
        private final String owner = "ada";
        private String state = "idle";

        @Override
        @Counted(value = "jobs", tags = {"region=eu", "size={size}", "owner={this.owner}", "model={return.model}"})
        public Result train(String size, int epochs) {
            return new Result(size + "-model");
        }

        @Override
        @Counted(value = "jobs", tags = {"default={this.state}", "before={-this.state}", "after={+this.state}"})
        public void finish() {
            state = "finished";
        }

        @Override
        @Counted(value = "jobs", tags = {"before={items}", "after={+items}"})
        public void drain(List<String> items) {
            items.clear();
        }

        @Override
        @Counted(value = "jobs", tags = {"message={failure.message}", "result={return}"})
        public String fail(Exception failure) throws Exception {
            throw failure;
        }

        @Override
        @Counted(value = "jobs", tags = {"id={id}", "result={return}"})
        public @Nullable String fetch(@Nullable String id) {
            return id;
        }

        @Override
        @Counted(value = "jobs", tags = "length={text.length()}")
        public void accept(String text) {
        }

        @Override
        public void ignored() {
        }
    }
}
