package com.gerardnantel.toolkit.telemetry.tags;

import static org.apache.commons.lang3.StringUtils.capitalize;

import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Step;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.apache.commons.lang3.ClassUtils;

/**
 * Finds what a path step reads on a class or a parameterized type. The JDK doesn't open its classes to reflection, so members that can't be
 * accessed are passed over, for example the {@code size()} of a private list class for that of {@link java.util.List}.
 *
 * <p>
 * A class can have several declarations of one method with different return types, such as the bridge methods the compiler generates and
 * those of its interfaces. They all run the same code, but the next step needs the most specific return type. A class's own declaration has
 * it, while interfaces that don't extend each other can declare it in any order.
 */
final class StepAccessorFinder {
    private static final MethodHandle MAP_GET = MethodHandleFinder.findVirtual(Map.class, "get", Object.class, Object.class);
    private static final Type MAP_VALUE_TYPE = Map.class.getTypeParameters()[1];

    private StepAccessorFinder() {
    }

    static Optional<Accessor> find(Type type, Step step, boolean canCallPrivateMethods) {
        if (step.isCall()) {
            return findNarrowest(type, knownType -> findMethod(knownType, step.name(), canCallPrivateMethods));
        }
        return findNarrowest(type, knownType -> findMapKey(knownType, step.name()))
                .or(() -> findNarrowest(type, knownType -> findRecordComponent(knownType, step.name())))
                .or(() -> findNarrowest(type, knownType -> findGetter(knownType, step.name(), canCallPrivateMethods)))
                .or(() -> findNarrowest(type, knownType -> findBooleanGetter(knownType, step.name(), canCallPrivateMethods)))
                .or(() -> findNarrowest(type, knownType -> findField(knownType, step.name())));
    }

    private static Optional<Accessor> findNarrowest(Type type, Function<Type, Optional<Accessor>> findOnKnownType) {
        return DeclaredTypeResolver.knownTypesOf(type)
                .stream()
                .flatMap(knownType -> findOnKnownType.apply(knownType).stream())
                .reduce(Accessor::orNarrower);
    }

    private static Optional<Accessor> findMethod(Type type, String name, boolean canCallPrivateMethods) {
        List<Method> declarations = lineage(type)
                .flatMap(ancestor -> declaredMethod(ancestor, name))
                .filter(method -> isReadable(method, canCallPrivateMethods))
                .toList();
        return accessMethods(type, declarations, StepAccessorFinder::isWrittenInClass).findFirst()
                .or(() -> accessMethods(type, declarations, StepAccessorFinder::isWrittenInInterface).reduce(Accessor::orNarrower))
                .or(() -> accessMethods(type, declarations, Method::isBridge).findFirst());
    }

    private static Stream<Class<?>> lineage(Type type) {
        Iterable<Class<?>> ancestors = ClassUtils.hierarchy(DeclaredTypeResolver.rawClass(type), ClassUtils.Interfaces.INCLUDE);
        return Stream.concat(StreamSupport.stream(ancestors.spliterator(), false), Stream.of(Object.class));
    }

    private static Stream<Method> declaredMethod(Class<?> type, String name) {
        try {
            return Stream.of(type.getDeclaredMethod(name));
        } catch (NoSuchMethodException e) {
            return Stream.empty();
        }
    }

    private static boolean isReadable(Method method, boolean canCallPrivateMethods) {
        return returnsValue(method) && isInstanceMember(method.getModifiers()) && (canCallPrivateMethods || isNotPrivate(method));
    }

    private static boolean returnsValue(Method method) {
        return method.getReturnType() != void.class;
    }

    private static boolean isInstanceMember(int modifiers) {
        return !Modifier.isStatic(modifiers);
    }

    private static boolean isNotPrivate(Method method) {
        return !Modifier.isPrivate(method.getModifiers());
    }

    private static Stream<Accessor> accessMethods(Type type, List<Method> declarations, Predicate<Method> isCandidate) {
        return declarations.stream().filter(isCandidate).flatMap(method -> accessMethod(type, method).stream());
    }

    private static Optional<Accessor> accessMethod(Type type, Method method) {
        try {
            Type returnType = DeclaredTypeResolver.resolve(method.getGenericReturnType(), type, method.getDeclaringClass());
            return Optional.of(toAccessor(lookupIn(method.getDeclaringClass()).unreflect(method), returnType));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static MethodHandles.Lookup lookupIn(Class<?> type) {
        try {
            return MethodHandles.privateLookupIn(type, MethodHandles.lookup());
        } catch (IllegalAccessException e) {
            return MethodHandles.publicLookup();
        }
    }

    private static boolean isWrittenInClass(Method method) {
        return isNotBridge(method) && isNotInterface(method.getDeclaringClass());
    }

    private static boolean isNotBridge(Method method) {
        return !method.isBridge();
    }

    private static boolean isNotInterface(Class<?> type) {
        return !type.isInterface();
    }

    private static boolean isWrittenInInterface(Method method) {
        return isNotBridge(method) && method.getDeclaringClass().isInterface();
    }

    private static Optional<Accessor> findMapKey(Type type, String key) {
        if (Map.class.isAssignableFrom(DeclaredTypeResolver.rawClass(type))) {
            Type valueType = DeclaredTypeResolver.resolve(MAP_VALUE_TYPE, type, Map.class);
            return Optional.of(toAccessor(MethodHandles.insertArguments(MAP_GET, 1, key), valueType));
        }
        return Optional.empty();
    }

    private static Optional<Accessor> findRecordComponent(Type type, String name) {
        return Stream.ofNullable(DeclaredTypeResolver.rawClass(type).getRecordComponents())
                .flatMap(Arrays::stream)
                .filter(component -> component.getName().equals(name))
                .map(RecordComponent::getAccessor)
                .flatMap(componentMethod -> accessMethod(type, componentMethod).stream())
                .findFirst();
    }

    private static Optional<Accessor> findGetter(Type type, String name, boolean canCallPrivateMethods) {
        return findMethod(type, "get" + capitalize(name), canCallPrivateMethods);
    }

    private static Optional<Accessor> findBooleanGetter(Type type, String name, boolean canCallPrivateMethods) {
        return findMethod(type, "is" + capitalize(name), canCallPrivateMethods).filter(StepAccessorFinder::isBoolean);
    }

    private static boolean isBoolean(Accessor accessor) {
        return accessor.valueType() == Boolean.class;
    }

    private static Optional<Accessor> findField(Type type, String name) {
        return lineage(type)
                .flatMap(ancestor -> declaredField(ancestor, name))
                .filter(field -> isInstanceMember(field.getModifiers()))
                .flatMap(field -> accessField(type, field).stream())
                .findFirst();
    }

    private static Stream<Field> declaredField(Class<?> type, String name) {
        try {
            return Stream.of(type.getDeclaredField(name));
        } catch (NoSuchFieldException e) {
            return Stream.empty();
        }
    }

    private static Optional<Accessor> accessField(Type type, Field field) {
        try {
            Type fieldType = DeclaredTypeResolver.resolve(field.getGenericType(), type, field.getDeclaringClass());
            return Optional.of(toAccessor(lookupIn(field.getDeclaringClass()).unreflectGetter(field), fieldType));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static Accessor toAccessor(MethodHandle handle, Type valueType) {
        return new Accessor(handle.asType(Accessor.STEP_HANDLE_TYPE), valueType);
    }
}
