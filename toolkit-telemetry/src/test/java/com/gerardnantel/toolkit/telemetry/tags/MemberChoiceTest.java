package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests which member a tag uses when several bounds or interfaces of a value's type offer one. */
class MemberChoiceTest {

    @ParameterizedTest
    @ValueSource(strings = {"readVariable", "readVariableWithBoundsReversed", "readConcreteClass"})
    void readsTheSameGetterHoweverTheValueIsDeclared(String methodName) {
        assertThat(prepare(methodName, "ready={value.ready}").read(new Bean(), new Object[] {new Status()}, null)).contains("get");
    }

    @Test
    void readsABooleanGetterWhenNoBoundHasAnother() {
        TagReader reader = prepare("readVariable", "done={value.done}");
        assertThat(reader.read(new Bean(), new Object[] {new Status()}, null)).contains("true");
    }

    @ParameterizedTest
    @ValueSource(strings = {"readWildcardFirst", "readWildcardLast"})
    void readsAPathAfterTheMostSpecificDeclaration(String methodName) {
        TagReader reader = prepare(methodName, "name={source.jobs().getFirst().name}");
        assertThat(reader.read(new Bean(), new Object[] {new FixedSource()}, null)).contains("job-1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"readWildcardFirst", "readWildcardLast"})
    void rejectsAMistakeAfterTheMostSpecificDeclaration(String methodName) {
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(methodName, "name={source.jobs().getFirst().nmae}"))
                .withMessageContaining("has no readable property nmae");
    }

    @ParameterizedTest
    @ValueSource(strings = {"readBroadFirst", "readBroadLast"})
    void comparesTheTypeArgumentsOfAnEnclosingClass(String methodName) {
        TagReader reader = prepare(methodName, "name={source.slot().content.name}");
        assertThat(reader.read(new Bean(), new Object[] {new FixedShelf()}, null)).contains("job-1");
    }

    private static TagReader prepare(String methodName, String tag) {
        return TagReaderFactory.prepare(TaggedMethod.withOwnTags(findMethod(methodName), Bean.class), List.of(tag)).getFirst();
    }

    private static Method findMethod(String name) {
        return Arrays.stream(Bean.class.getDeclaredMethods())
                .filter(method -> method.getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    /** An interface with the getter that is tried first. */
    @SuppressWarnings("unused")
    private interface HasObjectGetter {
        Object getReady();
    }

    /** An interface with boolean getters, whose type is narrower. */
    @SuppressWarnings("unused")
    private interface HasBooleanGetters {
        Boolean isReady();

        Boolean isDone();
    }

    /** A value whose two getters for one property return different values. */
    private static final class Status implements HasObjectGetter, HasBooleanGetters {
        @Override
        public Object getReady() {
            return "get";
        }

        @Override
        public Boolean isReady() {
            return true;
        }

        @Override
        public Boolean isDone() {
            return true;
        }
    }

    /** What the sources contain. */
    private record Job(String name) {
    }

    /** An interface that doesn't say what its list contains. */
    @SuppressWarnings("unused")
    private interface WildcardSource {
        List<?> jobs();
    }

    /** An interface that says what its list contains. */
    @SuppressWarnings("unused")
    private interface JobSource {
        List<Job> jobs();
    }

    /** Inherits the wildcard declaration first. */
    private interface WildcardFirstSource extends WildcardSource, JobSource {
    }

    /** Inherits the wildcard declaration last. */
    private interface WildcardLastSource extends JobSource, WildcardSource {
    }

    /** A value that has all the interfaces. */
    private static final class FixedSource implements WildcardFirstSource, WildcardLastSource {
        @Override
        public List<Job> jobs() {
            return List.of(new Job("job-1"));
        }
    }

    /** A class whose type variable is used by the class inside it. */
    private static final class Shelf<T> {
        private final T item;

        Shelf(T item) {
            this.item = item;
        }

        /** A class without type variables of its own. */
        @SuppressWarnings({"unused", "ClassCanBeStatic"})
        private final class Slot {
            private final T content = item;
        }
    }

    /** An interface that says little about the shelf. */
    @SuppressWarnings("unused")
    private interface BroadShelf {
        Shelf<? extends Record>.Slot slot();
    }

    /** An interface that says what is on the shelf. */
    @SuppressWarnings("unused")
    private interface JobShelf {
        Shelf<Job>.Slot slot();
    }

    /** Inherits the broad declaration first. */
    private interface BroadFirstShelf extends BroadShelf, JobShelf {
    }

    /** Inherits the broad declaration last. */
    private interface BroadLastShelf extends JobShelf, BroadShelf {
    }

    /** A value that has both interfaces. */
    private static final class FixedShelf implements BroadFirstShelf, BroadLastShelf {
        @Override
        public Shelf<Job>.Slot slot() {
            return new Shelf<>(new Job("job-1")).new Slot();
        }
    }

    /** A bean whose methods declare the values in different ways. */
    @SuppressWarnings("unused")
    private static final class Bean {
        <T extends HasObjectGetter & HasBooleanGetters> void readVariable(T value) {
        }

        <T extends HasBooleanGetters & HasObjectGetter> void readVariableWithBoundsReversed(T value) {
        }

        void readConcreteClass(Status value) {
        }

        void readWildcardFirst(WildcardFirstSource source) {
        }

        void readWildcardLast(WildcardLastSource source) {
        }

        void readBroadFirst(BroadFirstShelf source) {
        }

        void readBroadLast(BroadLastShelf source) {
        }
    }
}
