package com.gerardnantel.toolkit.lang.exceptions;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.unwrap;
import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Test;

/** Tests which wrappers {@link ExceptionUtils#unwrap} strips and where it stops. */
class UnwrapTest {
    @Test
    void stripsInvocationTargetExceptions() {
        IllegalStateException root = new IllegalStateException();

        assertThat(unwrap(new InvocationTargetException(root))).isSameAs(root);
        assertThat(unwrap(new InvocationTargetException(new InvocationTargetException(root)))).isSameAs(root);
    }

    @Test
    void stripsPlainRuntimeExceptions() {
        IllegalStateException specific = new IllegalStateException(new RuntimeException());

        assertThat(unwrap(new RuntimeException(specific))).isSameAs(specific);
        assertThat(unwrap(new RuntimeException(new RuntimeException(specific)))).isSameAs(specific);
    }

    @Test
    void stripsMixedWrappers() {
        IllegalStateException root = new IllegalStateException();
        RuntimeException chain = new RuntimeException(
                new RuntimeException(new InvocationTargetException(new RuntimeException(root)))
        );

        assertThat(unwrap(chain)).isSameAs(root);
    }

    @Test
    void stopsAtExecutionException() {
        ExecutionException execution = new ExecutionException(new IllegalStateException());

        assertThat(unwrap(execution)).isSameAs(execution);
        assertThat(unwrap(new RuntimeException(new InvocationTargetException(execution)))).isSameAs(execution);
    }

    @Test
    void stopsAtMoreSpecificRuntimeException() {
        IllegalStateException specific = new IllegalStateException(new RuntimeException());

        assertThat(unwrap(specific)).isSameAs(specific);
        assertThat(unwrap(new RuntimeException(specific))).isSameAs(specific);
    }

    @Test
    void keepsWrapperWithoutCause() {
        RuntimeException runtime = new RuntimeException();
        IllegalStateException illegalState = new IllegalStateException();

        assertThat(unwrap(runtime)).isSameAs(runtime);
        assertThat(unwrap(illegalState)).isSameAs(illegalState);
    }

    @Test
    void stopsOnCyclicChain() {
        RuntimeException first = new RuntimeException();
        RuntimeException second = new RuntimeException(first);
        first.initCause(second);

        assertThat(unwrap(second)).isSameAs(second);
    }

    @Test
    void returnsNullForNull() {
        assertThat(unwrap(null)).isNull();
    }
}
