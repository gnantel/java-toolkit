package com.gerardnantel.toolkit.telemetry.interception;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static java.util.stream.Collectors.toSet;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static org.apache.commons.lang3.ObjectUtils.isNotEmpty;

import com.gerardnantel.toolkit.telemetry.tags.ReturnedStage;
import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import com.gerardnantel.toolkit.telemetry.tags.TagReaders;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.MethodClassKey;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.MethodIntrospector.MetadataLookup;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ClassUtils;

/**
 * The methods with one telemetry annotation, prepared once per bean class.
 *
 * <p>
 * A call can arrive through another method than the annotated one, such as that of an interface, so the annotated method behind each called
 * method is remembered too.
 */
final class PreparedMethods<A extends Annotation> {
    private static final int NOT_INTERCEPTABLE = Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL;

    private final CallTelemetry<A> telemetry;
    private final Map<Class<?>, Map<Method, PreparedMethod>> methodsByBeanClass = new ConcurrentHashMap<>();
    private final Map<MethodClassKey, Optional<PreparedMethod>> methodsByCalledMethod = new ConcurrentHashMap<>();

    PreparedMethods(CallTelemetry<A> telemetry) {
        this.telemetry = telemetry;
    }

    boolean existOn(Class<?> targetClass) {
        return isNotEmpty(methodsOf(targetClass));
    }

    private Map<Method, PreparedMethod> methodsOf(Class<?> targetClass) {
        return methodsByBeanClass.computeIfAbsent(ClassUtils.getUserClass(targetClass), this::prepareAll);
    }

    private Map<Method, PreparedMethod> prepareAll(Class<?> beanClass) {
        return findAnnotations(beanClass).entrySet()
                .stream()
                .collect(toUnmodifiableMap(Map.Entry::getKey, entry -> prepare(entry.getValue(), entry.getKey(), beanClass)));
    }

    private Map<Method, A> findAnnotations(Class<?> beanClass) {
        if (AnnotationUtils.isCandidateClass(beanClass, telemetry.annotationType())) {
            return MethodIntrospector.selectMethods(beanClass, (MetadataLookup<A>) this::findAnnotation);
        }
        return Map.of();
    }

    private @Nullable A findAnnotation(Method method) {
        return method.getDeclaringClass().isInterface() ? null : method.getAnnotation(telemetry.annotationType());
    }

    private PreparedMethod prepare(A annotation, Method method, Class<?> beanClass) {
        requireInterceptable(annotation, method);
        boolean isStageAwaited = telemetry.awaitsCompletion() && ReturnedStage.isReturnedBy(method, beanClass);
        List<TagReader> tagReaders = prepareTags(telemetry.tagsOf(annotation), method, beanClass, isStageAwaited);
        MethodRecorder methodRecorder = createRecorder(annotation, method, beanClass, tagReaders);
        return new PreparedMethod(method, methodRecorder, isStageAwaited, tagReaders);
    }

    private static void requireInterceptable(Annotation annotation, Method method) {
        if ((method.getModifiers() & NOT_INTERCEPTABLE) != 0) {
            throw newIllegalArgument("Invalid {} on {}: a proxy can't intercept a private, static or final method", annotation, method);
        }
    }

    private static List<TagReader> prepareTags(List<String> tags, Method method, Class<?> beanClass, boolean isStageAwaited) {
        return isStageAwaited
                ? TagReaders.prepareForCompletion(method, beanClass, tags)
                : TagReaders.prepare(method, beanClass, tags);
    }

    private MethodRecorder createRecorder(A annotation, Method method, Class<?> beanClass, List<TagReader> tagReaders) {
        try {
            return telemetry.createRecorder(annotation, method, beanClass, tagReaders.stream().map(TagReader::key).collect(toSet()));
        } catch (IllegalArgumentException e) {
            throw asIllegalArgument(e, "Invalid {} on {}: {}", annotation, method, e.getMessage());
        }
    }

    Optional<PreparedMethod> find(Method calledMethod, Class<?> targetClass) {
        return methodsByCalledMethod.computeIfAbsent(
                new MethodClassKey(calledMethod, targetClass),
                key -> Optional.ofNullable(methodsOf(targetClass).get(AopUtils.getMostSpecificMethod(calledMethod, targetClass)))
        );
    }
}
