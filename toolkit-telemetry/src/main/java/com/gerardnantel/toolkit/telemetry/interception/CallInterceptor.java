package com.gerardnantel.toolkit.telemetry.interception;

import java.util.Objects;
import java.util.Optional;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;

/** Records the calls of prepared methods and passes every other call through. */
final class CallInterceptor implements MethodInterceptor {
    private final PreparedMethodRegistry<?> preparedMethodRegistry;

    CallInterceptor(PreparedMethodRegistry<?> preparedMethodRegistry) {
        this.preparedMethodRegistry = preparedMethodRegistry;
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        Object target = Objects.requireNonNull(invocation.getThis());
        Optional<PreparedMethod> preparedMethod = preparedMethodRegistry.find(invocation.getMethod(), target.getClass());
        return preparedMethod.isPresent() ? preparedMethod.get().callAndRecord(invocation, target) : invocation.proceed();
    }
}
