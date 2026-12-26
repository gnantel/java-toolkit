package com.gerardnantel.toolkit.telemetry.tags;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests which declaration of an inherited method a tag uses when a class and an interface both declare it. */
class InheritedMethodTest {

    @Test
    void usesTheReturnTypeOfTheClassRatherThanTheWiderOneOfTheInterface() throws NoSuchMethodException {
        assertThat(read("name={this.model.name}")).isEqualTo("model-9");
        assertThat(read("name={this.getModel().name}")).isEqualTo("model-9");
    }

    @Test
    void usesACompilerGeneratedMethodWhenTheOriginalIsNotAccessible() throws NoSuchMethodException {
        assertThat(read("capacity={text.capacity()}")).isEqualTo("8");
    }

    @SuppressWarnings("UnnecessaryStringBuilder")
    private static String read(String tag) throws NoSuchMethodException {
        Method method = NamedModelJob.class.getDeclaredMethod("run", StringBuilder.class);
        TagReader reader = TagReaderFactory.prepare(TaggedMethod.withOwnTags(method, NamedModelJob.class), List.of(tag)).getFirst();
        return reader.read(new NamedModelJob(), new Object[] {new StringBuilder(8)}, null).orElseThrow();
    }

    /** The wider type that the interface returns. */
    private interface Model {
    }

    /** The specific type that the class returns. */
    private record NamedModel(String name) implements Model {
    }

    /** An interface that declares the getter with the wider type. */
    @SuppressWarnings("unused")
    private interface ModelSource {
        Model getModel();
    }

    /** A superclass that declares the getter with the specific type. */
    @SuppressWarnings({"unused", "EffectivelyPrivate"})
    private static class NamedModelBase {
        public NamedModel getModel() {
            return new NamedModel("model-9");
        }
    }

    /** A bean for which the compiler generates a getter with the wider type. */
    @SuppressWarnings("unused")
    private static final class NamedModelJob extends NamedModelBase implements ModelSource {
        void run(StringBuilder text) {
        }
    }
}
