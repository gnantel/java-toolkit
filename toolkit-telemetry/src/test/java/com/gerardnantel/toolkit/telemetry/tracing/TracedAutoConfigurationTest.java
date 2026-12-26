package com.gerardnantel.toolkit.telemetry.tracing;

import static org.assertj.core.api.Assertions.assertThat;

import io.opentelemetry.sdk.trace.data.SpanData;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Tests that the dependency and a tracer are all that an application needs, and that it starts without them. */
class TracedAutoConfigurationTest {

    @Test
    void tracesWithTheTracerThatSpringBootConfigures() {
        new ApplicationContextRunner().withUserConfiguration(Application.class)
                .withBean(RecordedSpans.class)
                .withPropertyValues("management.tracing.sampling.probability=1")
                .run(context -> {
                    context.getBean(Greeter.class).greet();

                    assertThat(context.getBean(RecordedSpans.class).all()).extracting(SpanData::getName).containsExactly("Greeter.greet");
                });
    }

    @Test
    void doesNothingWithoutMicrometerTracingOnTheClasspath() {
        new ApplicationContextRunner().withUserConfiguration(Application.class)
                .withClassLoader(new FilteredClassLoader("io.micrometer.tracing"))
                .run(TracedAutoConfigurationTest::assertCallsAreNotIntercepted);
    }

    /** An application with everything that Spring Boot configures by itself. */
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class Application {
        @Bean
        Greeter greeter() {
            return new Greeter();
        }
    }

    @Test
    void doesNothingWithoutATracer() {
        TracedContextFactory.withoutTracer().withBean(Greeter.class).run(TracedAutoConfigurationTest::assertCallsAreNotIntercepted);
    }

    private static void assertCallsAreNotIntercepted(AssertableApplicationContext context) {
        assertThat(context).hasNotFailed().doesNotHaveBean(TracedAutoConfiguration.class);
        Greeter greeter = context.getBean(Greeter.class);
        assertThat(greeter.greet()).isEqualTo("Hello");
        assertThat(AopUtils.isAopProxy(greeter)).isFalse();
    }

    /** A bean with one traced method. */
    static class Greeter {
        @Traced
        public String greet() {
            return "Hello";
        }
    }
}
