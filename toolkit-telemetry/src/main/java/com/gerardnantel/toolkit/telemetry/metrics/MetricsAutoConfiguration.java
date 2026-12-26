package com.gerardnantel.toolkit.telemetry.metrics;

import com.gerardnantel.toolkit.telemetry.interception.CallAdvisorFactory;
import com.gerardnantel.toolkit.telemetry.interception.CallInterceptionRegistrar;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.aop.Advisor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.util.function.SingletonSupplier;

/**
 * Makes {@link Counted} and {@link Timed} work in applications that have a {@link MeterRegistry}.
 *
 * <p>
 * Spring creates advisors before other beans, so the registry is only looked up by the first recorded call: creating it any earlier would
 * leave it without the customizations that Spring Boot applies to it.
 */
@AutoConfiguration(
        afterName = "org.springframework.boot.micrometer.metrics.autoconfigure.CompositeMeterRegistryAutoConfiguration"
)
@ConditionalOnBean(MeterRegistry.class)
@Import(CallInterceptionRegistrar.class)
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public final class MetricsAutoConfiguration {
    // Outside advisors that have no order of their own, such as those of transactions, so that a failed commit counts as an error and
    // the commit is part of the time.
    private static final int ORDER = Ordered.LOWEST_PRECEDENCE - 100;

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor countedAdvisor(ObjectProvider<MeterRegistry> meterRegistry) {
        return CallAdvisorFactory.create(new CountedTelemetry(SingletonSupplier.of(meterRegistry::getObject)), ORDER);
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor timedAdvisor(ObjectProvider<MeterRegistry> meterRegistry) {
        return CallAdvisorFactory.create(new TimedTelemetry(SingletonSupplier.of(meterRegistry::getObject)), ORDER);
    }
}
