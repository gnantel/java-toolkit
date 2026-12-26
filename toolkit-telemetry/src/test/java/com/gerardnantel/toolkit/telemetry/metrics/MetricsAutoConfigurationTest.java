package com.gerardnantel.toolkit.telemetry.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Tests that the dependency and a meter registry are all that an application needs. */
class MetricsAutoConfigurationTest {

    @Test
    void countsWithTheRegistryThatSpringBootConfigures() {
        new ApplicationContextRunner().withUserConfiguration(Application.class).run(context -> {
            context.getBean(Greeter.class).greet();

            assertThat(RecordedCountReader.ofJobs(context.getBean(MeterRegistry.class)))
                    .containsOnly(Map.entry("jobs{application=greeter, error=false}", 1));
        });
    }

    /** An application with Spring Boot's own metrics and a tag on all of them. */
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class Application {
        @Bean
        MeterRegistryCustomizer<MeterRegistry> applicationTag() {
            return registry -> registry.config().commonTags("application", "greeter");
        }

        @Bean
        Greeter greeter() {
            return new Greeter();
        }
    }

    @Test
    void countsWhenSpringBootDoesNotSetUpProxies() {
        MetricsContextFactory.withRegistry().withPropertyValues("spring.aop.auto=false").withBean(Greeter.class).run(context -> {
            context.getBean(Greeter.class).greet();

            assertThat(RecordedCountReader.ofJobs(context.getBean(MeterRegistry.class))).containsOnly(Map.entry("jobs{error=false}", 1));
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void followsSpringBootsProxySettingWhenSpringBootDoesNotSetUpProxies(boolean isClassProxied) {
        MetricsContextFactory.withRegistry()
                .withPropertyValues("spring.aop.auto=false", "spring.aop.proxy-target-class=" + isClassProxied)
                .withBean("task", Task.class)
                .run(context -> assertThat(AopUtils.isCglibProxy(context.getBean("task"))).isEqualTo(isClassProxied));
    }

    /** A bean with an interface, which could be behind either kind of proxy. */
    static class Task implements Runnable {
        @Override
        @Counted("jobs")
        public void run() {
        }
    }

    @Test
    void doesNothingWithoutARegistry() {
        MetricsContextFactory.withoutRegistry().withBean(Greeter.class).run(context -> {
            Greeter greeter = context.getBean(Greeter.class);

            assertThat(greeter.greet()).isEqualTo("Hello");
            assertThat(AopUtils.isAopProxy(greeter)).isFalse();
        });
    }

    /** A bean with one counted method. */
    static class Greeter {
        @Counted("jobs")
        public String greet() {
            return "Hello";
        }
    }
}
