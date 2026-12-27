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

    private final Type knownType;
    private final String stepName;
    private final boolean canCallPrivateMethods;

    private StepAccessorFinder(Type knownType, String stepName, boolean canCallPrivateMethods) {
        this.knownType = knownType;
        this.stepName = stepName;
        this.canCallPrivateMethods = canCallPrivateMethods;
    }

    static Optional<Accessor> find(Type type, Step step, boolean canCallPrivateMethods) {
        List<StepAccessorFinder> finders = DeclaredTypeResolver.knownTypesOf(type)
                .stream()
                .map(knownType -> new StepAccessorFinder(knownType, step.name(), canCallPrivateMethods))
                .toList();
        return step.isCall() ? findNarrowest(finders, StepAccessorFinder::findCalledMethod) : findProperty(finders);
    }

    private static Optional<Accessor> findNarrowest(
            List<StepAccessorFinder> finders,
            Function<StepAccessorFinder, Optional<Accessor>> findOnKnownType
    ) {
        return finders.stream().flatMap(finder -> findOnKnownType.apply(finder).stream()).reduce(Accessor::orNarrower);
    }

    private Optional<Accessor> findCalledMethod() {
        return findMethod(stepName);
    }

    private Optional<Accessor> findMethod(String methodName) {
        List<Method> declarations = lineage()
                .flatMap(ancestor -> declaredMethod(ancestor, methodName))
                .filter(this::isReadable)
                .toList();
        return accessMethods(declarations, StepAccessorFinder::isWrittenInClass).findFirst()
                .or(() -> accessMethods(declarations, StepAccessorFinder::isWrittenInInterface).reduce(Accessor::orNarrower))
                .or(() -> accessMethods(declarations, Method::isBridge).findFirst());
    }

    private Stream<Class<?>> lineage() {
        Iterable<Class<?>> ancestors = ClassUtils.hierarchy(DeclaredTypeResolver.rawClass(knownType), ClassUtils.Interfaces.INCLUDE);
        return Stream.concat(StreamSupport.stream(ancestors.spliterator(), false), Stream.of(Object.class));
    }

    private static Stream<Method> declaredMethod(Class<?> type, String name) {
        try {
            return Stream.of(type.getDeclaredMethod(name));
        } catch (NoSuchMethodException e) {
            return Stream.empty();
        }
    }

    private boolean isReadable(Method method) {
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

    private Stream<Accessor> accessMethods(List<Method> declarations, Predicate<Method> isCandidate) {
        return declarations.stream().filter(isCandidate).flatMap(method -> accessMethod(method).stream());
    }

    private Optional<Accessor> accessMethod(Method method) {
        try {
            Type returnType = DeclaredTypeResolver.resolve(method.getGenericReturnType(), knownType, method.getDeclaringClass());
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

    private static Optional<Accessor> findProperty(List<StepAccessorFinder> finders) {
        return findNarrowest(finders, StepAccessorFinder::findMapKey)
                .or(() -> findNarrowest(finders, StepAccessorFinder::findRecordComponent))
                .or(() -> findNarrowest(finders, StepAccessorFinder::findGetter))
                .or(() -> findNarrowest(finders, StepAccessorFinder::findBooleanGetter))
                .or(() -> findNarrowest(finders, StepAccessorFinder::findField));
    }

    private Optional<Accessor> findMapKey() {
        if (Map.class.isAssignableFrom(DeclaredTypeResolver.rawClass(knownType))) {
            Type valueType = DeclaredTypeResolver.resolve(MAP_VALUE_TYPE, knownType, Map.class);
            return Optional.of(toAccessor(MethodHandles.insertArguments(MAP_GET, 1, stepName), valueType));
        }
        return Optional.empty();
    }

    private Optional<Accessor> findRecordComponent() {
        return Stream.ofNullable(DeclaredTypeResolver.rawClass(knownType).getRecordComponents())
                .flatMap(Arrays::stream)
                .filter(component -> component.getName().equals(stepName))
                .map(RecordComponent::getAccessor)
                .flatMap(componentMethod -> accessMethod(componentMethod).stream())
                .findFirst();
    }

    private Optional<Accessor> findGetter() {
        return findMethod("get" + capitalize(stepName));
    }

    private Optional<Accessor> findBooleanGetter() {
        return findMethod("is" + capitalize(stepName)).filter(StepAccessorFinder::isBoolean);
    }

    private static boolean isBoolean(Accessor accessor) {
        return accessor.valueType() == Boolean.class;
    }

    private Optional<Accessor> findField() {
        return lineage()
                .flatMap(ancestor -> declaredField(ancestor, stepName))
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

    private Optional<Accessor> accessField(Field field) {
        try {
            Type fieldType = DeclaredTypeResolver.resolve(field.getGenericType(), knownType, field.getDeclaringClass());
            return Optional.of(toAccessor(lookupIn(field.getDeclaringClass()).unreflectGetter(field), fieldType));
        } catch (IllegalAccessException e) {
            return Optional.empty();
        }
    }

    private static Accessor toAccessor(MethodHandle handle, Type valueType) {
        return new Accessor(handle.asType(Accessor.STEP_HANDLE_TYPE), valueType);
    }
}
