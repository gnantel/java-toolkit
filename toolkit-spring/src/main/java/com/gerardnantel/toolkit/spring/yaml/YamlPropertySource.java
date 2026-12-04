package com.gerardnantel.toolkit.spring.yaml;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.annotation.AliasFor;

/**
 * A {@link PropertySource} that also reads YAML files ({@code .yml} or {@code .yaml}), so a {@code @Configuration} class can keep its
 * defaults in YAML next to its code, for example {@code @YamlPropertySource("classpath:com/example/orders/orders.defaults.yaml")}. Other
 * resources are read as properties files.
 *
 * <p>
 * Like any {@code @PropertySource}, these sources rank below Spring Boot's own configuration ({@code application.yaml}, environment
 * variables, command-line arguments), which therefore override them.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PropertySource(value = "", factory = YamlAwarePropertySourceFactory.class)
public @interface YamlPropertySource {
    /** The resource locations to load, with or without a {@code classpath:} prefix. */
    @AliasFor(annotation = PropertySource.class)
    String[] value();
}
