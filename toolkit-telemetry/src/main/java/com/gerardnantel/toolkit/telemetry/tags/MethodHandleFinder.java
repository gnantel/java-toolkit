package com.gerardnantel.toolkit.telemetry.tags;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalState;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Finds method handles for methods this package knows at compile time, so that a missing one is a programming error. */
final class MethodHandleFinder {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    private MethodHandleFinder() {
    }

    static MethodHandle findStatic(Class<?> owner, String name, Class<?> returnType, Class<?> parameterType) {
        try {
            return LOOKUP.findStatic(owner, name, MethodType.methodType(returnType, parameterType));
        } catch (ReflectiveOperationException e) {
            throw asIllegalState(e);
        }
    }

    static MethodHandle findVirtual(Class<?> owner, String name, Class<?> returnType, Class<?> parameterType) {
        try {
            return LOOKUP.findVirtual(owner, name, MethodType.methodType(returnType, parameterType));
        } catch (ReflectiveOperationException e) {
            throw asIllegalState(e);
        }
    }
}
