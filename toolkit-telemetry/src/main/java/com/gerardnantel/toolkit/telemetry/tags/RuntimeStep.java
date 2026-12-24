package com.gerardnantel.toolkit.telemetry.tags;

import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Step;
import java.lang.invoke.MethodHandle;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

/**
 * A step from a value whose declared type says nothing about it. The step is looked up by the value's actual class, once per class. A class
 * without it is logged once and gives no value.
 */
final class RuntimeStep {
    private static final Logger LOGGER = LogManager.getLogger(RuntimeStep.class);
    private static final MethodHandle READ = KnownMethods.findVirtual(RuntimeStep.class, "read", Object.class, Object.class);

    private final Step step;
    private final ClassValue<MethodHandle> handlesByClass = new ClassValue<>() {
        @Override
        protected MethodHandle computeValue(Class<?> type) {
            return findHandle(type);
        }
    };

    private RuntimeStep(Step step) {
        this.step = step;
    }

    static Accessor accessor(Step step) {
        return new Accessor(READ.bindTo(new RuntimeStep(step)), Object.class);
    }

    @Nullable
    Object read(Object value) throws Throwable {
        return (Object) handlesByClass.get(value.getClass()).invokeExact(value);
    }

    private MethodHandle findHandle(Class<?> type) {
        return StepAccessors.find(type, step, false).map(Accessor::handle).orElseGet(() -> reportMissing(type));
    }

    private MethodHandle reportMissing(Class<?> type) {
        LOGGER.warn("Tags that read {} have no value for {}, which doesn't have it", step, type);
        return Accessor.STEP_WITHOUT_VALUE;
    }
}
