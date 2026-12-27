package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.reflect.Type;

/**
 * Checks whether one type says at least as much about a value as another. Both are types that {@link DeclaredTypeResolver} resolved.
 *
 * <p>
 * A type argument says what is known about a value that is read, whether it was declared as a wildcard or not. Types are therefore compared
 * as if every argument were one: a {@code List<Job>} is more specific than a {@code List<Object>}.
 */
final class TypeSpecificityChecker {
    private TypeSpecificityChecker() {
    }

    static boolean isAtLeastAsSpecific(Type type, Type other) {
        return DeclaredTypeResolver.knownTypesOf(other)
                .stream()
                .allMatch(
                        otherBound -> DeclaredTypeResolver.knownTypesOf(type).stream().anyMatch(bound -> satisfiesBound(bound, otherBound))
                );
    }

    private static boolean satisfiesBound(Type type, Type bound) {
        Class<?> boundClass = DeclaredTypeResolver.rawClass(bound);
        return boundClass.isAssignableFrom(DeclaredTypeResolver.rawClass(type)) && hasArgumentsAtLeastAsSpecific(type, bound, boundClass);
    }

    private static boolean hasArgumentsAtLeastAsSpecific(Type type, Type bound, Class<?> boundClass) {
        return DeclaredTypeResolver.typeArguments(bound, boundClass)
                .entrySet()
                .stream()
                .allMatch(
                        argument -> isAtLeastAsSpecific(
                                DeclaredTypeResolver.resolve(argument.getKey(), type, boundClass),
                                argument.getValue()
                        )
                );
    }
}
