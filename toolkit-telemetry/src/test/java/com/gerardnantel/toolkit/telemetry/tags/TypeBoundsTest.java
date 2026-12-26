package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests what the bounds of type variables say about a value when they are inherited, shared by several types or recursive. */
class TypeBoundsTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                    "inheritedBound={jobs.getFirst().name}",
                    "narrowestOfSeveralBounds={source.getJob().name}",
                    "narrowestProperty={source.job.name}",
                    "narrowestOfSeveralInterfaces={combined.getJob().name}",
                    "argumentInItsOwnBound={jobs.getFirst().self.self.name}",
                    "mutualBounds={left.right.left.right.name}"
            }
    )
    void readsAMemberOfTheBound(String tag) {
        assertThat(prepare(tag).read(new Bean(), arguments(), null)).contains("job-1");
    }

    @Test
    void readsAMapKeyEvenWhenAnotherBoundHasAGetter() {
        assertThat(prepare("owner={labels.owner}").read(new Bean(), arguments(), null)).contains("key");
    }

    @Test
    void readsAGetterEvenWhenAnotherBoundHasAField() {
        assertThat(prepare("id={ticket.id}").read(new Bean(), arguments(), null)).contains("getter");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                    "inheritedBound={jobs.getFirst().nmae}",
                    "narrowestOfSeveralBounds={source.getJob().nmae}",
                    "narrowestProperty={source.job.nmae}",
                    "narrowestOfSeveralInterfaces={combined.getJob().nmae}",
                    "argumentInItsOwnBound={jobs.getFirst().self.self.nmae}",
                    "mutualBounds={left.right.left.right.nmae}"
            }
    )
    void rejectsAMistakeAfterTheBound(String tag) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(tag)).withMessageContaining("has no readable property nmae");
    }

    private static TagReader prepare(String tag) {
        return TagReaderFactory.prepare(TaggedMethod.withOwnTags(runMethod(), Bean.class), List.of(tag)).getFirst();
    }

    private static Method runMethod() {
        return Arrays.stream(Bean.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("run"))
                .findFirst()
                .orElseThrow();
    }

    private static Object[] arguments() {
        Jobs<Job> jobs = new Jobs<>();
        jobs.add(new Job());
        return new Object[] {jobs, new FixedSource(), new FixedSource(), new Left<>(), new OwnedLabels(), new IdentifiedTicket()};
    }

    /** A class whose type variable is bounded by the class itself. */
    @SuppressWarnings("unused")
    private static class Named<T extends Named<T>> {
        private final String name = "job-1";

        @SuppressWarnings("unchecked")
        T getSelf() {
            return (T) this;
        }
    }

    /** What the bounds lead to. */
    private static final class Job extends Named<Job> {
    }

    /** A list that only states the type of its elements as a bound. */
    private static final class Jobs<T extends Job> extends ArrayList<T> {
        private static final long serialVersionUID = 1L;
    }

    /** An interface that says little about its value. */
    @SuppressWarnings("unused")
    private interface AnySource {
        Object getJob();
    }

    /** An interface that has the same method with a narrower return type. */
    @SuppressWarnings("unused")
    private interface JobSource {
        Job getJob();
    }

    /** An interface that inherits both methods. */
    private interface CombinedSource extends AnySource, JobSource {
    }

    /** A value that has all the interfaces. */
    private static final class FixedSource implements CombinedSource {
        @Override
        public Job getJob() {
            return new Job();
        }
    }

    /** A class whose bound refers to another class with a bound that refers back. */
    @SuppressWarnings("unused")
    private static final class Left<T extends Right<?>> {
        private final String name = "job-1";

        @SuppressWarnings("unchecked")
        T getRight() {
            return (T) new Right<>();
        }
    }

    /** The other class. */
    @SuppressWarnings("unused")
    private static final class Right<T extends Left<?>> {
        private final String name = "job-1";

        @SuppressWarnings("unchecked")
        T getLeft() {
            return (T) new Left<>();
        }
    }

    /** An interface with a getter that a map key can share its name with. */
    @SuppressWarnings("unused")
    private interface Owned {
        String getOwner();
    }

    /** A map that also has the getter. */
    private static final class OwnedLabels extends HashMap<String, Object> implements Owned {
        private static final long serialVersionUID = 1L;

        OwnedLabels() {
            super(Map.of("owner", "key"));
        }

        @Override
        public String getOwner() {
            return "getter";
        }
    }

    /** A class with a field that a getter can share its name with. */
    @SuppressWarnings("unused")
    private static class Ticket {
        private final String id = "field";
    }

    /** An interface with a getter whose type is wider than that of the field. */
    @SuppressWarnings("unused")
    private interface Identified {
        Object getId();
    }

    /** A value that has both the field and the getter. */
    private static final class IdentifiedTicket extends Ticket implements Identified {
        @Override
        public Object getId() {
            return "getter";
        }
    }

    /** A bean with a method that has tags. */
    @SuppressWarnings("unused")
    private static final class Bean {
        <S extends AnySource & JobSource, L extends Map<String, Object> & Owned, K extends Ticket & Identified> void run(
                Jobs<?> jobs,
                S source,
                CombinedSource combined,
                Left<?> left,
                L labels,
                K ticket
        ) {
        }
    }
}
