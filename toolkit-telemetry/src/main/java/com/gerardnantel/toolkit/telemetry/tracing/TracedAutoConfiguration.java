package com.gerardnantel.toolkit.telemetry.tracing;

import com.gerardnantel.toolkit.telemetry.interception.CallAdvisorFactory;
import com.gerardnantel.toolkit.telemetry.interception.CallInterceptionRegistrar;
import io.micrometer.tracing.Tracer;
import org.springframework.aop.Advisor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.util.function.SingletonSupplier;

/**
 * Makes {@link Traced} work in applications that have a {@link Tracer}. Micrometer Tracing is an optional dependency, so its classes can be
 * missing.
 *
 * <p>
 * Spring creates advisors before other beans, so the tracer is only looked up by the first traced call: creating it any earlier would keep
 * Spring from applying all of its post-processors to the tracer and to the beans it needs.
 */
@AutoConfiguration(afterName = "org.springframework.boot.micrometer.tracing.autoconfigure.MicrometerTracingAutoConfiguration")
@ConditionalOnClass(Tracer.class)
@ConditionalOnBean(Tracer.class)
@Import(CallInterceptionRegistrar.class)
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public final class TracedAutoConfiguration {
    // Outside the advisors of the metric annotations, so that a method's metrics are recorded while its span is current.
    private static final int ORDER = Ordered.LOWEST_PRECEDENCE - 200;

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor tracedAdvisor(ObjectProvider<Tracer> tracer) {
        return CallAdvisorFactory.create(new TracedTelemetry(SingletonSupplier.of(tracer::getObject)), ORDER);
    }
}
