package com.gerardnantel.toolkit.telemetry.interception;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static java.util.stream.Collectors.groupingBy;

import com.gerardnantel.toolkit.telemetry.tags.TaggedMethod;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.commons.lang3.ClassUtils;
import org.apache.commons.lang3.reflect.MethodUtils;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ReflectionUtils;

/**
 * The methods of a bean's class that one annotation applies to, because they have it or implement an interface method that has it.
 *
 * <p>
 * The search for annotated interface methods starts from the interfaces of the bean's class, rather than from its methods, because the
 * class can inherit the implementing method from a superclass that doesn't have the interface.
 */
final class AnnotatedMethods {
    private final Class<?> beanClass;
    private final Class<? extends Annotation> annotationType;

    private AnnotatedMethods(Class<?> beanClass, Class<? extends Annotation> annotationType) {
        this.beanClass = beanClass;
        this.annotationType = annotationType;
    }

    static Set<TaggedMethod> find(Class<?> beanClass, Class<? extends Annotation> annotationType) {
        if (AnnotationUtils.isCandidateClass(beanClass, annotationType)) {
            AnnotatedMethods annotatedMethods = new AnnotatedMethods(beanClass, annotationType);
            return Stream.concat(annotatedMethods.findOnClass(), annotatedMethods.findOnInterfaces())
                    .collect(Collectors.toUnmodifiableSet());
        }
        return Set.of();
    }

    private Stream<TaggedMethod> findOnClass() {
        return MethodIntrospector.selectMethods(beanClass, this::isAnnotatedInClass)
                .stream()
                .map(method -> TaggedMethod.withOwnTags(method, beanClass));
    }

    private boolean isAnnotatedInClass(Method method) {
        return isNotInInterface(method) && method.isAnnotationPresent(annotationType);
    }

    private static boolean isNotInInterface(Method method) {
        return !method.getDeclaringClass().isInterface();
    }

    private Stream<TaggedMethod> findOnInterfaces() {
        return annotatedInterfaceMethodsByImplementation().entrySet()
                .stream()
                .map(entry -> toTaggedMethod(entry.getKey(), entry.getValue()));
    }

    private Map<Method, List<Method>> annotatedInterfaceMethodsByImplementation() {
        return ClassUtils.getAllInterfaces(beanClass)
                .stream()
                .flatMap(type -> MethodUtils.getMethodsListWithAnnotation(type, annotationType, false, true).stream())
                .filter(ReflectionUtils.USER_DECLARED_METHODS::matches)
                .collect(groupingBy(method -> AopUtils.getMostSpecificMethod(method, beanClass)));
    }

    private TaggedMethod toTaggedMethod(Method implementation, List<Method> interfaceMethods) {
        return new TaggedMethod(implementation, chooseAnnotatedMethod(implementation, interfaceMethods), beanClass);
    }

    private Method chooseAnnotatedMethod(Method implementation, List<Method> interfaceMethods) {
        if (implementation.isAnnotationPresent(annotationType)) {
            return implementation;
        }
        List<Method> candidates = interfaceMethods.stream().filter(method -> isNotOverridden(method, interfaceMethods)).toList();
        if (candidates.size() > 1) {
            throw newIllegalArgument(
                    "Conflicting @{} annotations for {} in beans of {}, on {}. Annotate the class's own method to choose",
                    annotationType.getSimpleName(),
                    implementation,
                    beanClass,
                    candidates
            );
        }
        return candidates.getFirst();
    }

    private static boolean isNotOverridden(Method method, List<Method> methodsWithSameImplementation) {
        return methodsWithSameImplementation.stream()
                .noneMatch(other -> isStrictSubtype(other.getDeclaringClass(), method.getDeclaringClass()));
    }

    private static boolean isStrictSubtype(Class<?> type, Class<?> other) {
        return type != other && other.isAssignableFrom(type);
    }
}
