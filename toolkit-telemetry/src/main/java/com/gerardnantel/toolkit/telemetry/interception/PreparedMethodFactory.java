package com.gerardnantel.toolkit.telemetry.interception;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static java.util.stream.Collectors.toSet;
import static java.util.stream.Collectors.toUnmodifiableMap;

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
import java.util.Set;

/** Checks the methods of a bean class that have one telemetry annotation, and prepares them for recording their calls. */
final class PreparedMethodFactory<A extends Annotation> {
    private static final int NOT_INTERCEPTABLE = Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL;

    private final CallTelemetry<A> telemetry;

    PreparedMethodFactory(CallTelemetry<A> telemetry) {
        this.telemetry = telemetry;
    }

    Map<Method, PreparedMethod> createAll(Class<?> beanClass) {
        return new AnnotatedMethodsFinder(beanClass, telemetry.annotationType()).find()
                .stream()
                .collect(toUnmodifiableMap(TaggedMethod::implementation, this::create));
    }

    private PreparedMethod create(TaggedMethod taggedMethod) {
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
}
