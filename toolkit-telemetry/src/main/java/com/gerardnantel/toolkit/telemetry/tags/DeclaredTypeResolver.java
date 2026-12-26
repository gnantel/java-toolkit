package com.gerardnantel.toolkit.telemetry.tags;

import static java.util.Objects.requireNonNullElse;
import static java.util.stream.Collectors.toMap;

import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.lang3.reflect.TypeUtils;

/**
 * Works out what is known about a value from the generic type it is declared with, such as {@code Job} for the elements of a
 * {@code List<? extends Job>}. What isn't known, such as the elements of a raw {@link List}, is an {@link Object}.
 *
 * <p>
 * Resolved types contain no type variables, and one with several bounds is a wildcard with those bounds. {@code TypeUtils.unrollVariables}
 * doesn't replace every variable: it keeps variables that have no argument, ignores their bounds, and in some versions never returns for a
 * class that refers to itself, such as {@code Node<T>} with a {@code Node<T> next}. Inside its own bound, as in {@code T extends Chain<T>},
 * a type variable only has its argument, or is unknown without one.
 *
 * <p>
 * A type argument says what is known about a value that is read, whether it was declared as a wildcard or not. Types are therefore compared
 * as if every argument were one: a {@code List<Job>} is more specific than a {@code List<Object>}.
 */
final class DeclaredTypeResolver {
    private DeclaredTypeResolver() {
    }

    static Type resolveOnBean(Type typeInMethod, Method method, Class<?> beanClass) {
        return resolve(typeInMethod, beanClass, method.getDeclaringClass());
    }

    static Type resolve(Type memberType, Type resolvedOwner, Class<?> declaringClass) {
        return resolve(memberType, typeArguments(resolvedOwner, declaringClass), Set.of());
    }

    private static Map<TypeVariable<?>, Type> typeArguments(Type resolvedOwner, Class<?> declaringClass) {
        if (declaringClass == Object.class) {
            return Map.of();
        }
        return requireNonNullElse(TypeUtils.getTypeArguments(resolvedOwner, declaringClass), Map.of());
    }

    private static Type resolve(Type type, Map<TypeVariable<?>, Type> typeArguments, Set<TypeVariable<?>> enclosingVariables) {
        return switch (type) {
            case TypeVariable<?> variable when enclosingVariables.contains(variable) -> typeArguments.get(variable);
            case TypeVariable<?> variable -> resolveVariable(variable, typeArguments, enclosingVariables);
            case WildcardType wildcard -> intersect(resolveAll(wildcard.getUpperBounds(), typeArguments, enclosingVariables));
            case ParameterizedType parameterized -> resolveParameterized(parameterized, typeArguments, enclosingVariables);
            case GenericArrayType array -> Object[].class;
            default -> type;
        };
    }

    private static Type resolveVariable(
            TypeVariable<?> variable,
            Map<TypeVariable<?>, Type> typeArguments,
            Set<TypeVariable<?>> enclosingVariables
    ) {
        Set<TypeVariable<?>> enclosingWithVariable = new HashSet<>(enclosingVariables);
        enclosingWithVariable.add(variable);
        Type argument = resolve(
                typeArguments.getOrDefault(variable, Object.class),
                withArgument(typeArguments, variable, Object.class),
                enclosingWithVariable
        );
        Stream<Type> declaredBounds = resolveAll(
                variable.getBounds(),
                withArgument(typeArguments, variable, argument),
                enclosingWithVariable
        );
        return intersect(Stream.concat(Stream.of(argument), declaredBounds));
    }

    private static Map<TypeVariable<?>, Type> withArgument(
            Map<TypeVariable<?>, Type> typeArguments,
            TypeVariable<?> variable,
            Type argument
    ) {
        Map<TypeVariable<?>, Type> extendedArguments = new HashMap<>(typeArguments);
        extendedArguments.put(variable, argument);
        return extendedArguments;
    }

    private static Stream<Type> resolveAll(
            Type[] types,
            Map<TypeVariable<?>, Type> typeArguments,
            Set<TypeVariable<?>> enclosingVariables
    ) {
        return Arrays.stream(types).map(type -> resolve(type, typeArguments, enclosingVariables));
    }

    private static Type intersect(Stream<Type> types) {
        List<Type> bounds = types.flatMap(type -> knownTypesOf(type).stream()).toList();
        Type[] narrowestBounds = bounds.stream()
                .filter(bound -> isNotNarrowed(bound, bounds))
                .collect(toMap(DeclaredTypeResolver::rawClass, bound -> bound, (first, repeated) -> first, LinkedHashMap::new))
                .values()
                .toArray(Type[]::new);
        return narrowestBounds.length == 1
                ? narrowestBounds[0]
                : TypeUtils.wildcardType().withUpperBounds(narrowestBounds).build();
    }

    static List<Type> knownTypesOf(Type resolvedType) {
        return resolvedType instanceof WildcardType wildcard ? List.of(wildcard.getUpperBounds()) : List.of(resolvedType);
    }

    private static boolean isNotNarrowed(Type bound, List<Type> bounds) {
        return bounds.stream().noneMatch(other -> isNarrower(other, bound));
    }

    private static boolean isNarrower(Type type, Type other) {
        return rawClass(type) != rawClass(other) && rawClass(other).isAssignableFrom(rawClass(type));
    }

    static Class<?> rawClass(Type classOrParameterizedType) {
        return TypeUtils.getRawType(classOrParameterizedType, null);
    }

    private static Type resolveParameterized(
            ParameterizedType type,
            Map<TypeVariable<?>, Type> typeArguments,
            Set<TypeVariable<?>> enclosingVariables
    ) {
        Type ownerType = Optional.ofNullable(type.getOwnerType())
                .map(owner -> resolve(owner, typeArguments, enclosingVariables))
                .orElse(null);
        return TypeUtils.parameterizeWithOwner(ownerType, rawClass(type), resolveArguments(type, typeArguments, enclosingVariables));
    }

    private static Type[] resolveArguments(
            ParameterizedType type,
            Map<TypeVariable<?>, Type> typeArguments,
            Set<TypeVariable<?>> enclosingVariables
    ) {
        TypeVariable<?>[] parameters = rawClass(type).getTypeParameters();
        Type[] arguments = resolveAll(type.getActualTypeArguments(), typeArguments, enclosingVariables).toArray(Type[]::new);
        Map<TypeVariable<?>, Type> extendedArguments = new HashMap<>(typeArguments);
        IntStream.range(0, parameters.length).forEach(index -> extendedArguments.put(parameters[index], arguments[index]));
        return resolveAll(parameters, extendedArguments, enclosingVariables).toArray(Type[]::new);
    }

    static boolean isAtLeastAsSpecific(Type type, Type other) {
        return knownTypesOf(other).stream()
                .allMatch(otherBound -> knownTypesOf(type).stream().anyMatch(bound -> satisfiesBound(bound, otherBound)));
    }

    private static boolean satisfiesBound(Type type, Type bound) {
        Class<?> boundClass = rawClass(bound);
        return boundClass.isAssignableFrom(rawClass(type)) && hasArgumentsAtLeastAsSpecific(type, bound, boundClass);
    }

    private static boolean hasArgumentsAtLeastAsSpecific(Type type, Type bound, Class<?> boundClass) {
        return typeArguments(bound, boundClass).entrySet()
                .stream()
                .allMatch(argument -> isAtLeastAsSpecific(resolve(argument.getKey(), type, boundClass), argument.getValue()));
    }
}
