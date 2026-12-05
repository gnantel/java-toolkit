package com.gerardnantel.toolkit.spring.yaml;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** Tests that YAML defaults loaded with {@link YamlPropertySource} bind and yield to application properties. */
class YamlPropertySourceTest {
    private static final GreetingSettings DEFAULT_SETTINGS = new GreetingSettings(
            "Hello",
            List.of("en", "fr"),
            Map.of("en", "Hello", "fr", "Bonjour")
    );

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner();

    @Test
    void bindsDefaultsFromClasspathPrefixedLocation() {
        contextRunner
                .withUserConfiguration(ClasspathPrefixedConfiguration.class)
                .run(context -> assertThat(context.getBean(GreetingSettings.class)).isEqualTo(DEFAULT_SETTINGS));
    }

    @Test
    void bindsDefaultsFromUnprefixedLocation() {
        contextRunner
                .withUserConfiguration(UnprefixedConfiguration.class)
                .run(context -> assertThat(context.getBean(GreetingSettings.class)).isEqualTo(DEFAULT_SETTINGS));
    }

    @Test
    void applicationPropertiesOverrideDefaults() {
        contextRunner
                .withUserConfiguration(ClasspathPrefixedConfiguration.class)
                .withPropertyValues("greeting.salutation=Hi")
                .run(
                        context -> assertThat(context.getBean(GreetingSettings.class).salutation())
                                .isEqualTo("Hi")
                );
    }

    /** Greeting settings bound from the YAML defaults. */
    @ConfigurationProperties("greeting")
    record GreetingSettings(String salutation, List<String> languages, Map<String, String> translations) {
    }

    /** Loads the defaults through a {@code classpath:} location. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(GreetingSettings.class)
    @YamlPropertySource("classpath:com/gerardnantel/toolkit/spring/yaml/greeting.defaults.yaml")
    static class ClasspathPrefixedConfiguration {
    }

    /** Loads the defaults through a location without a prefix. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(GreetingSettings.class)
    @YamlPropertySource("com/gerardnantel/toolkit/spring/yaml/greeting.defaults.yaml")
    static class UnprefixedConfiguration {
    }
}
