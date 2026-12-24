package com.gerardnantel.toolkit.telemetry.interception;

import java.lang.reflect.Method;
import org.springframework.aop.support.StaticMethodMatcherPointcut;

/**
 * Selects the annotated methods. Spring asks it about every bean as the bean is created, and stops at the first method that matches, so the
 * class filter prepares all of the class's methods for a mistake in any of them to stop the application from starting.
 */
final class PreparedMethodPointcut extends StaticMethodMatcherPointcut {
    private final PreparedMethods<?> preparedMethods;

    PreparedMethodPointcut(PreparedMethods<?> preparedMethods) {
        this.preparedMethods = preparedMethods;
        setClassFilter(preparedMethods::existOn);
    }

    @Override
    public boolean matches(Method method, Class<?> targetClass) {
        return preparedMethods.find(method, targetClass).isPresent();
    }
}
