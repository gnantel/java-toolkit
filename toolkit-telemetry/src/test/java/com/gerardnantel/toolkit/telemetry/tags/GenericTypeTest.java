package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that paths are checked through generic types when a tag is prepared, and during the call where a type is unknown. */
class GenericTypeTest {
    private static final Job JOB = new UrgentJob("job-1", 9);

    @ParameterizedTest
    @CsvSource(
        {
                "listElement={jobs.getFirst().name},                      job-1",
                "mapValue={jobsByName.first.name},                        job-1",
                "mapSubclass={registry.first.name},                       job-1",
                "nested={jobsByTeam.red.getFirst().name},                 job-1",
                "mapEntry={jobsByName.entrySet().iterator().next().value.name}, job-1",
                "wildcard={boundedJobs.getFirst().name},                  job-1",
                "firstBound={job.name},                                   job-1",
                "secondBound={job.get()},                                 supplied",
                "boundOfTheClass={anyBox.content.name},                   job-1",
                "genericRecord={page.items.getFirst().name},              job-1",
                "selfReference={node.next.next.value.name},               job-1",
                "innerClass={node.cursor.current.name},                   job-1",
                "recursiveBound={chain.following.following.label},        link",
                "inheritedField={this.config.name},                       job-1",
                "inheritedGetter={this.currentConfig.name},               job-1",
                "inheritedMethod={this.configs().getFirst().name},        job-1",
                "inheritedParameter={config.name},                        job-1",
                "returnValue={return.getFirst().name},                    job-1",
                "array={jobArray.getClass().simpleName},                  Job[]",
                "arrayOfGenericType={jobLists.getClass().simpleName},     List[]",
                "arrayOfTypeVariable={configArray.getClass().simpleName}, Job[]"
        }
    )
    void readsThroughAGenericType(String tag, String expected) {
        assertThat(read(tag)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                    "listElement={jobs.getFirst().nmae}",
                    "mapValue={jobsByName.first.nmae}",
                    "mapSubclass={registry.first.nmae}",
                    "nested={jobsByTeam.red.getFirst().nmae}",
                    "mapEntry={jobsByName.entrySet().iterator().next().value.nmae}",
                    "wildcard={boundedJobs.getFirst().nmae}",
                    "severalBounds={job.nmae}",
                    "boundOfTheClass={anyBox.content.nmae}",
                    "genericRecord={page.items.getFirst().nmae}",
                    "selfReference={node.next.next.value.nmae}",
                    "innerClass={node.cursor.current.nmae}",
                    "recursiveBound={chain.following.following.nmae}",
                    "inheritedField={this.config.nmae}",
                    "inheritedGetter={this.currentConfig.nmae}",
                    "inheritedMethod={this.configs().getFirst().nmae}",
                    "inheritedParameter={config.nmae}",
                    "returnValue={return.getFirst().nmae}",
                    "arrayOfGenericType={jobLists.nmae}",
                    "arrayOfTypeVariable={configArray.nmae}"
            }
    )
    void rejectsAMistakeAfterAGenericType(String tag) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(tag))
                .withMessageContaining(tag)
                .withMessageContaining("has no readable property nmae");
    }

    @ParameterizedTest
    @ValueSource(strings = {"x={jobs.getFirst().priority}", "x={boundedJobs.getFirst().priority}"})
    void rejectsAMemberThatOnlyASubclassHas(String tag) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(tag))
                .withMessageContaining("Job has no readable property priority");
    }

    @ParameterizedTest
    @CsvSource(
        {
                "object={anything.priority},                      9",
                "objectValue={labels.first.priority},             9",
                "rawList={rawJobs.getFirst().priority},           9",
                "rawMap={rawLabels.first.priority},               9",
                "unboundedWildcard={anyJobs.getFirst().priority}, 9",
                "lowerBound={superJobs.getFirst().priority},      9"
        }
    )
    void looksUpAnUnknownTypeDuringTheCall(String tag, String expected) {
        assertThat(read(tag)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                    "object={anything.nmae}",
                    "objectValue={labels.first.nmae}",
                    "rawList={rawJobs.getFirst().nmae}",
                    "rawMap={rawLabels.first.nmae}"
            }
    )
    void hasNoValueForAMistakeAfterAnUnknownType(String tag) {
        assertThat(prepare(tag).read(new Trainer(), arguments(), List.of(JOB))).isEmpty();
    }

    private static String read(String tag) {
        return prepare(tag).read(new Trainer(), arguments(), List.of(JOB)).orElseThrow();
    }

    private static TagReader prepare(String tag) {
        return TagReaderFactory.prepare(TaggedMethod.withOwnTags(trainMethod(), Trainer.class), List.of(tag)).getFirst();
    }

    private static Method trainMethod() {
        return Arrays.stream(BaseTrainer.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("train"))
                .findFirst()
                .orElseThrow();
    }

    private static Object[] arguments() {
        List<Job> jobs = List.of(JOB);
        Map<String, Job> jobsByName = Map.of("first", JOB);
        JobRegistry registry = new JobRegistry();
        registry.put("first", JOB);
        Node<Job> node = new Node<>(JOB, new Node<>(JOB, new Node<>(JOB, null)));
        return new Object[] {
                JOB,
                jobs,
                jobsByName,
                registry,
                Map.of("red", jobs),
                jobs,
                JOB,
                new Box<>(JOB),
                new Page<>(jobs),
                node,
                new Link(),
                new Job[] {JOB},
                new List[] {jobs},
                new Job[] {JOB},
                JOB,
                jobsByName,
                jobs,
                jobsByName,
                jobs,
                jobs
        };
    }

    /** What the generic types contain. */
    @SuppressWarnings("unused")
    private static class Job {
        private final String name;

        Job(String name) {
            this.name = name;
        }
    }

    /** A job with a member of its own. */
    @SuppressWarnings("unused")
    private static final class UrgentJob extends Job implements Supplier<String> {
        private final int priority;

        UrgentJob(String name, int priority) {
            super(name);
            this.priority = priority;
        }

        @Override
        public String get() {
            return "supplied";
        }
    }

    /** A map whose type arguments are set by the class. */
    private static final class JobRegistry extends HashMap<String, Job> {
        private static final long serialVersionUID = 1L;
    }

    /** A class whose own type variable has a bound. */
    private record Box<T extends Job>(T content) {
    }

    /** A generic type that contains another one. */
    private record Page<T>(List<T> items) {
    }

    /** A generic class that refers to itself. */
    @SuppressWarnings("unused")
    private static final class Node<T> {
        private final T value;
        private final @Nullable Node<T> next;
        private final Cursor cursor = new Cursor();

        Node(T value, @Nullable Node<T> next) {
            this.value = value;
            this.next = next;
        }

        /** A class that uses the type variable of the class around it. */
        private final class Cursor {
            T getCurrent() {
                return value;
            }
        }
    }

    /** A class whose type variable is bounded by the class itself. */
    @SuppressWarnings("unused")
    private static class Chain<T extends Chain<T>> {
        private final String label = "link";

        @SuppressWarnings("unchecked")
        T getFollowing() {
            return (T) this;
        }
    }

    /** The end of the recursion. */
    private static final class Link extends Chain<Link> {
    }

    /** A superclass whose type variable is filled in by the bean. */
    @SuppressWarnings({"unused", "rawtypes"})
    private static class BaseTrainer<T> {
        private final T config;

        BaseTrainer(T config) {
            this.config = config;
        }

        T getCurrentConfig() {
            return config;
        }

        List<T> configs() {
            return List.of(config);
        }

        <J extends Job & Supplier<String>, C extends Chain<C>> List<T> train(
                T config,
                List<Job> jobs,
                Map<String, Job> jobsByName,
                JobRegistry registry,
                Map<String, List<Job>> jobsByTeam,
                List<? extends Job> boundedJobs,
                J job,
                Box<?> anyBox,
                Page<Job> page,
                Node<Job> node,
                C chain,
                Job[] jobArray,
                List<Job>[] jobLists,
                T[] configArray,
                Object anything,
                Map<String, Object> labels,
                List rawJobs,
                Map rawLabels,
                List<?> anyJobs,
                List<? super Job> superJobs
        ) {
            return List.of(config);
        }
    }

    /** The bean. */
    private static final class Trainer extends BaseTrainer<Job> {
        Trainer() {
            super(JOB);
        }
    }
}
