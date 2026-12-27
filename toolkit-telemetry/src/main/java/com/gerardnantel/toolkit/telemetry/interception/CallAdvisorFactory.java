package com.gerardnantel.toolkit.telemetry.interception;

import java.lang.annotation.Annotation;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;

/** Creates the Spring advisors that record the calls of annotated bean methods. */
public final class CallAdvisorFactory {
    private CallAdvisorFactory() {
    }

    /**
     * Creates the advisor of one annotation. It must be a bean with the infrastructure role in a context that imports
     * {@link CallInterceptionRegistrar}.
     *
     * @param order
     *            the advisor's position among the others around a method, where the lowest value is outermost
     */
    public static <A extends Annotation> Advisor create(CallTelemetry<A> telemetry, int order) {
        PreparedMethodRegistry preparedMethodRegistry = new PreparedMethodRegistry(new PreparedMethodFactory<>(telemetry));
        DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor(
                new PreparedMethodPointcut(preparedMethodRegistry),
                new CallInterceptor(preparedMethodRegistry)
        );
        advisor.setOrder(order);
        return advisor;
    }
}
