package com.gerardnantel.toolkit.telemetry.tags;

import static org.apache.commons.lang3.StringUtils.capitalize;

import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Step;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.apache.commons.lang3.ClassUtils;

/**
 * Finds what a path step reads on a class. The JDK doesn't open its classes to reflection, so members that can't be accessed are passed
 * over, for example the {@code size()} of a private list class for that of {@link java.util.List}.
 *
 * <p>
 * A class can have several declarations of one method with different return types, such as the bridge methods the compiler generates and
 * those of its interfaces. They all run the same code, but the next step needs the most specific return type.
 */
final class StepAccessors {
    private static final Comparator<Method> MOST_SPECIFIC_FIRST = Comparator.comparing(Method::isBridge)
            .thenComparing(method -> method.getDeclaringClass().isInterface());
    private static final MethodHandle MAP_GET = KnownMethods.findVirtual(Map.class, "get", Object.class, Object.class);

    private StepAccessors() {
    }

    static Optional<Accessor> find(Class<?> type, Step step, boolean canCallPrivateMethods) {
        if (step.isCall()) {
            return findMethod(type, step.name(), canCallPrivateMethods);
        }
        if (Map.class.isAssignableFrom(type)) {
            return Optional.of(accessMapKey(step.name()));
        }
        return findRecordComponent(type, step.name())
                .or(() -> findGetter(type, step.name(), canCallPrivateMethods))
                .or(() -> findField(type, step.name()));
    }

    private static Optional<Accessor> findMethod(Class<?> type, String name, boolean canCallPrivateMethods) {
        return lineage(type)
                .flatMap(ancestor -> declaredMethod(ancestor, name))
                .filter(method -> isReadable(method, canCallPrivateMethods))
                .sorted(MOST_SPECIFIC_FIRST)
                .flatMap(method -> accessMethod(method).stream())
                .findFirst();
    }

    private static Stream<Class<?>> lineage(Class<?> type) {
        Iterable<Class<?>> ancestors = ClassUtils.hierarchy(type, ClassUtils.Interfaces.INCLUDE);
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

    private static Optional<Accessor> accessMethod(Method method) {
        try {
            return Optional.of(toAccessor(lookupIn(method.getDeclaringClass()).unreflect(method), method.getReturnType()));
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

    private static Accessor accessMapKey(String key) {
        return toAccessor(MethodHandles.insertArguments(MAP_GET, 1, key), Object.class);
    }

    private static Optional<Accessor> findRecordComponent(Class<?> type, String name) {
        return Stream.ofNullable(type.getRecordComponents())
                .flatMap(Arrays::stream)
                .filter(component -> component.getName().equals(name))
                .map(RecordComponent::getAccessor)
                .flatMap(componentMethod -> accessMethod(componentMethod).stream())
                .findFirst();
    }

    private static Optional<Accessor> findGetter(Class<?> type, String name, boolean canCallPrivateMethods) {
        return findMethod(type, "get" + capitalize(name), canCallPrivateMethods)
                .or(() -> findMethod(type, "is" + capitalize(name), canCallPrivateMethods).filter(StepAccessors::isBoolean));
    }

    private static boolean isBoolean(Accessor accessor) {
        return accessor.valueType() == Boolean.class;
    }

    private static Optional<Accessor> findField(Class<?> type, String name) {
        return lineage(type)
                .flatMap(ancestor -> declaredField(ancestor, name))
                .filter(field -> isInstanceMember(field.getModifiers()))
                .flatMap(field -> accessField(field).stream())
                .findFirst();
    }

    private static Stream<Field> declaredField(Class<?> type, String name) {
        try {
            return Stream.of(type.getDeclaredField(name));
        } catch (NoSuchFieldException e) {
            return Stream.empty();
        }
    }

    private static Optional<Accessor> accessField(Field field) {
        try {
            return Optional.of(toAccessor(lookupIn(field.getDeclaringClass()).unreflectGetter(field), field.getType()));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static Accessor toAccessor(MethodHandle handle, Class<?> valueType) {
        return new Accessor(handle.asType(Accessor.STEP_HANDLE_TYPE), valueType);
    }
}
