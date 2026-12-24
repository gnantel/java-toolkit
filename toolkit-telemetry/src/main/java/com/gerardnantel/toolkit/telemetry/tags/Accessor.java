package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Type;
import java.util.Objects;
import org.apache.commons.lang3.ClassUtils;
import org.apache.commons.lang3.reflect.TypeUtils;

/** Reads a value as an {@link Object}, and knows the type the value is declared with, as {@link DeclaredTypes} resolves it. */
record Accessor(MethodHandle handle, Type valueType) {
    static final MethodType STEP_HANDLE_TYPE = MethodType.methodType(Object.class, Object.class);
    static final MethodHandle STEP_WITHOUT_VALUE = MethodHandles.empty(STEP_HANDLE_TYPE);

    private static final MethodHandle IS_NULL = KnownMethods.findStatic(Objects.class, "isNull", boolean.class, Object.class);

    Accessor {
        valueType = valueType instanceof Class<?> valueClass ? ClassUtils.primitiveToWrapper(valueClass) : valueType;
    }

    Accessor thenUnlessNull(Accessor step) {
        MethodHandle nullSafeStep = MethodHandles.guardWithTest(IS_NULL, STEP_WITHOUT_VALUE, step.handle());
        return new Accessor(MethodHandles.filterReturnValue(handle, nullSafeStep), step.valueType());
    }

    Accessor orNarrower(Accessor other) {
        return TypeUtils.isAssignable(other.valueType(), valueType) ? other : this;
    }
}
