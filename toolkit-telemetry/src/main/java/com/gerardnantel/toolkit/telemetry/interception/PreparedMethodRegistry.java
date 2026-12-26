package com.gerardnantel.toolkit.telemetry.interception;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static java.util.stream.Collectors.toSet;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static org.apache.commons.lang3.ObjectUtils.isNotEmpty;

import com.gerardnantel.toolkit.telemetry.tags.ReturnedStageInspector;
import com.gerardnantel.toolkit.telemetry.tags.TagReader;
import com.gerardnantel.toolkit.telemetry.tags.TagReaderFactory;
import com.gerardnantel.toolkit.telemetry.tags.TaggedMethod;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.MethodClassKey;
import org.springframework.util.ClassUtils;

/**
 * Prepares the methods with one telemetry annotation, once per bean class, and looks them up.
 *
 * <p>
 * The methods are kept by the method that runs, which can implement the annotated one. A call can arrive through another method, such as
 * that of an interface, so what is prepared for each called method is remembered too.
 */
final class PreparedMethodRegistry<A extends Annotation> {
    private static final int NOT_INTERCEPTABLE = Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL;

    private final CallTelemetry<A> telemetry;
    private final Map<Class<?>, Map<Method, PreparedMethod>> methodsByBeanClass = new ConcurrentHashMap<>();
    private final Map<MethodClassKey, Optional<PreparedMethod>> methodsByCalledMethod = new ConcurrentHashMap<>();

    PreparedMethodRegistry(CallTelemetry<A> telemetry) {
        this.telemetry = telemetry;
    }

    boolean hasMethodsOn(Class<?> targetClass) {
        return isNotEmpty(methodsOf(targetClass));
    }

    private Map<Method, PreparedMethod> methodsOf(Class<?> targetClass) {
        return methodsByBeanClass.computeIfAbsent(ClassUtils.getUserClass(targetClass), this::prepareAll);
    }

    private Map<Method, PreparedMethod> prepareAll(Class<?> beanClass) {
        return new AnnotatedMethodsFinder(beanClass, telemetry.annotationType()).find()
                .stream()
                .collect(toUnmodifiableMap(TaggedMethod::implementation, this::prepare));
    }

    private PreparedMethod prepare(TaggedMethod taggedMethod) {
        A annotation = taggedMethod.annotatedMethod().getAnnotation(telemetry.annotationType());
        requireInterceptable(annotation, taggedMethod);
        boolean isStageAwaited = ReturnedStageInspector.returnsStage(taggedMethod);
        List<TagReader> tagReaders = prepareTags(telemetry.tagsOf(annotation), taggedMethod, isStageAwaited);
        MethodRecorder methodRecorder = createRecorder(annotation, taggedMethod, tagReaders);
        return new PreparedMethod(taggedMethod.implementation(), methodRecorder, isStageAwaited, tagReaders);
    }

    private static void requireInterceptable(Annotation annotation, TaggedMethod taggedMethod) {
        if (isNotInterceptable(taggedMethod.annotatedMethod()) || isNotInterceptableOnBean(taggedMethod)) {
            throw newIllegalArgument(
                    "Invalid {} on {}: a proxy can't intercept {}, because it is private, static or final",
                    annotation,
                    taggedMethod,
                    taggedMethod.implementation()
            );
        }
    }

    private static boolean isNotInterceptable(Method method) {
        return (method.getModifiers() & NOT_INTERCEPTABLE) != 0;
    }

    private static boolean isNotInterceptableOnBean(TaggedMethod taggedMethod) {
        // The methods of a JDK proxy, such as a generated client, are final. Spring intercepts them through their interfaces.
        return isNotInterceptable(taggedMethod.implementation()) && isNotJdkProxy(taggedMethod.beanClass());
    }

    private static boolean isNotJdkProxy(Class<?> beanClass) {
        return !Proxy.isProxyClass(beanClass);
    }

    private static List<TagReader> prepareTags(List<String> tags, TaggedMethod taggedMethod, boolean isStageAwaited) {
        return isStageAwaited ? TagReaderFactory.prepareForCompletion(taggedMethod, tags) : TagReaderFactory.prepare(taggedMethod, tags);
    }

    private MethodRecorder createRecorder(A annotation, TaggedMethod taggedMethod, List<TagReader> tagReaders) {
        Set<String> tagKeys = tagReaders.stream().map(TagReader::key).collect(toSet());
        try {
            return telemetry.createRecorder(annotation, taggedMethod.implementation(), taggedMethod.beanClass(), tagKeys);
        } catch (IllegalArgumentException e) {
            throw asIllegalArgument(e, "Invalid {} on {}: {}", annotation, taggedMethod, e.getMessage());
        }
    }

    Optional<PreparedMethod> find(Method calledMethod, Class<?> targetClass) {
        return methodsByCalledMethod.computeIfAbsent(
                new MethodClassKey(calledMethod, targetClass),
                key -> Optional.ofNullable(methodsOf(targetClass).get(AopUtils.getMostSpecificMethod(calledMethod, targetClass)))
        );
    }
}
