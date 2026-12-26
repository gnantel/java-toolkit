package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests what each form of tag reads from a call. */
class TagReaderFactoryTest {
    private static final TrainingConfig CONFIG = new TrainingConfig(3, new Region("eu"));

    private final Trainer trainer = new Trainer();

    @ParameterizedTest
    @CsvSource(
        {
                "region=eu,                                      eu",
                "query=a=b,                                      a=b",
                "job={jobId},                                    job-1",
                "retries={config.maxRetries},                    3",
                "region={config.region.code},                    eu",
                "type={config.getClass().simpleName},            TrainingConfig",
                "items={items.size()},                           2",
                "empty={items.isEmpty()},                        false",
                "last={items.getLast().toUpperCase()},           SECOND",
                "priority={priority},                            7",
                "priority={priority.intValue()},                 7",
                "owner={labels.owner},                           ann",
                "labels={labels.size()},                         3",
                "nested={labels.config.region.code},             eu",
                "nestedItems={labels.items.size()},              2",
                "status={this.status},                           idle",
                "inherited={this.trainerName},                   base",
                "getter={this.displayName},                      Trainer base",
                "booleanGetter={this.ready},                     true",
                "computed={this.sizeBucket()},                   small",
                "inheritedMethod={this.describe()},              described",
                "interfaceMethod={summary.size()},               5",
                "inheritedInterfaceMethod={summary.label()},     label",
                "interfaceClass={summary.getClass().simpleName}, FixedSummary",
                "before={-this.status},                          idle"
        }
    )
    void readsBeforeTheCall(String tag, String expected) {
        TagReader reader = prepare(tag);

        assertThat(reader.isReadAfterCall()).isFalse();
        assertThat(reader.read(trainer, arguments(), null)).contains(expected);
    }

    @ParameterizedTest
    @CsvSource(
        {
                "model={return.modelId},   model-9",
                "model={+return.modelId},  model-9",
                "status={+this.status},    idle",
                "result={return},          TrainingResult[modelId=model-9]"
        }
    )
    void readsAfterTheCall(String tag, String expected) {
        TagReader reader = prepare(tag);

        assertThat(reader.isReadAfterCall()).isTrue();
        assertThat(reader.read(trainer, arguments(), new TrainingResult("model-9"))).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"x={return}", "x={return.modelId}", "x={config.region.code}", "x={labels.unknown.code}", "x={priority.intValue()}"}
    )
    void hasNoValueWhenAnythingOnThePathIsNull(String tag) {
        assertThat(prepare(tag).read(trainer, new Object[] {"job-1", new TrainingConfig(3, null), List.of(), Map.of(), null, null}, null))
                .isEmpty();
    }

    @Test
    void readsMutableStateAtTheTimeOfReading() {
        TagReader reader = prepare("status={this.status}");
        assertThat(reader.read(trainer, arguments(), null)).contains("idle");

        trainer.start();

        assertThat(reader.read(trainer, arguments(), null)).contains("running");
    }

    @Test
    void looksUpEachRuntimeClassOfAnObject() {
        TagReader reader = prepare("value={labels.value.name}");

        assertThat(readNameOfLabel(reader, new Named("first"))).contains("first");
        assertThat(readNameOfLabel(reader, new OtherNamed("second"))).contains("second");
        assertThat(readNameOfLabel(reader, new Named("third"))).contains("third");
        assertThat(readNameOfLabel(reader, Map.of("name", "fourth"))).contains("fourth");
    }

    private Optional<String> readNameOfLabel(TagReader reader, Object value) {
        return reader.read(trainer, new Object[] {"job-1", CONFIG, List.of(), Map.of("value", value), 7, null}, null);
    }

    @Test
    void keepsTheOrderAndKeysOfTheTags() {
        List<TagReader> readers = TagReaderFactory
                .prepare(TaggedMethod.withOwnTags(trainMethod(), Trainer.class), List.of("job={jobId}", "region=eu"));

        assertThat(readers).extracting(TagReader::key).containsExactly("job", "region");
    }

    private static TagReader prepare(String tag) {
        return TagReaderFactory.prepare(TaggedMethod.withOwnTags(trainMethod(), Trainer.class), List.of(tag)).getFirst();
    }

    private static Method trainMethod() {
        return Arrays.stream(Trainer.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("train"))
                .findFirst()
                .orElseThrow();
    }

    private static Object[] arguments() {
        Map<String, Object> labels = new HashMap<>(Map.of("owner", "ann", "config", CONFIG, "items", List.of("a", "b")));
        return new Object[] {"job-1", CONFIG, List.of("first", "second"), labels, 7, new FixedSummary()};
    }

    /** A property nested in a parameter. */
    private record Region(String code) {
    }

    /** A record parameter. */
    private record TrainingConfig(int maxRetries, @Nullable Region region) {
    }

    /** A return value. */
    private record TrainingResult(String modelId) {
    }

    /** A map value with a name. */
    private record Named(String name) {
    }

    /** An unrelated class that also has a name. */
    private record OtherNamed(String name) {
    }

    /** An interface whose method is inherited by another interface. */
    @SuppressWarnings("unused")
    private interface Labelled {
        default String label() {
            return "label";
        }
    }

    /** A parameter declared as an interface. */
    @SuppressWarnings("unused")
    private interface Summary extends Labelled {
        int size();
    }

    /** The class behind the interface. */
    private static final class FixedSummary implements Summary {
        @Override
        public int size() {
            return 5;
        }
    }

    /** A superclass with members that the bean inherits. */
    @SuppressWarnings("unused")
    private static class BaseTrainer {
        private final String trainerName = "base";

        String getDisplayName() {
            return "Trainer " + trainerName;
        }

        String describe() {
            return "described";
        }
    }

    /** A bean with a method that has tags. */
    @SuppressWarnings("unused")
    private static final class Trainer extends BaseTrainer {
        private String status = "idle";

        TrainingResult train(
                String jobId,
                TrainingConfig config,
                List<String> items,
                Map<String, Object> labels,
                int priority,
                Summary summary
        ) {
            return new TrainingResult(jobId);
        }

        void start() {
            status = "running";
        }

        boolean isReady() {
            return status.equals("idle");
        }

        private String sizeBucket() {
            return "small";
        }
    }
}
