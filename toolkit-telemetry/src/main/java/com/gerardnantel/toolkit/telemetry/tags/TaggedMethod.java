package com.gerardnantel.toolkit.telemetry.tags;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import org.springframework.util.ClassUtils;

/**
 * A method whose calls have tags.
 *
 * @param implementation
 *            the method that runs, whose declared types the tags are checked against
 * @param annotatedMethod
 *            the method the tags are written on: the same one, or an interface method that it implements. Tags refer to parameters by their
 *            names in this method, which must be compiled with {@code -parameters} if they do
 * @param beanClass
 *            the class of the instances the method is called on, which {@code this} refers to
 */
public record TaggedMethod(Method implementation, Method annotatedMethod, Class<?> beanClass) {

    /** A method that has the tags itself. */
    public static TaggedMethod withOwnTags(Method method, Class<?> beanClass) {
        return new TaggedMethod(method, method, beanClass);
    }

    Method methodWithDeclaredTypes() {
        // The methods of a JDK proxy, such as a generated client, have no generic types.
        return Proxy.isProxyClass(beanClass) ? findOnProxiedInterface().orElse(implementation) : implementation;
    }

    private Optional<Method> findOnProxiedInterface() {
        return Arrays.stream(beanClass.getInterfaces())
                .filter(annotatedMethod.getDeclaringClass()::isAssignableFrom)
                .map(type -> ClassUtils.getMethodIfAvailable(type, implementation.getName(), implementation.getParameterTypes()))
                .filter(Objects::nonNull)
                .filter(interfaceMethod -> interfaceMethod.getReturnType() == implementation.getReturnType())
                .findFirst();
    }

    /** Describes where a mistake in the tags is, and which class it is a mistake for. */
    @Override
    public String toString() {
        return annotatedMethod + " for beans of " + beanClass;
    }
}
