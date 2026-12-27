package com.gerardnantel.toolkit.telemetry.interception;

import static org.apache.commons.lang3.ObjectUtils.isNotEmpty;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.MethodClassKey;
import org.springframework.util.ClassUtils;

/**
 * Looks up the prepared methods of one telemetry annotation, and keeps them so that each bean class is prepared once.
 *
 * <p>
 * The methods are kept by the method that runs, which can implement the annotated one. A call can arrive through another method, such as
 * that of an interface, so what is prepared for each called method is remembered too.
 */
final class PreparedMethodRegistry {
    private final PreparedMethodFactory<?> preparedMethodFactory;
    private final Map<Class<?>, Map<Method, PreparedMethod>> methodsByBeanClass = new ConcurrentHashMap<>();
    private final Map<MethodClassKey, Optional<PreparedMethod>> methodsByCalledMethod = new ConcurrentHashMap<>();

    PreparedMethodRegistry(PreparedMethodFactory<?> preparedMethodFactory) {
        this.preparedMethodFactory = preparedMethodFactory;
    }

    boolean hasMethodsOn(Class<?> targetClass) {
        return isNotEmpty(methodsOf(targetClass));
    }

    private Map<Method, PreparedMethod> methodsOf(Class<?> targetClass) {
        return methodsByBeanClass.computeIfAbsent(ClassUtils.getUserClass(targetClass), preparedMethodFactory::createAll);
    }

    Optional<PreparedMethod> find(Method calledMethod, Class<?> targetClass) {
        return methodsByCalledMethod.computeIfAbsent(
                new MethodClassKey(calledMethod, targetClass),
                key -> Optional.ofNullable(methodsOf(targetClass).get(AopUtils.getMostSpecificMethod(calledMethod, targetClass)))
        );
    }
}
