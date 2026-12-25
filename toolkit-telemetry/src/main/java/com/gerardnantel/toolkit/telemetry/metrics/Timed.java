package com.gerardnantel.toolkit.telemetry.metrics;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Records how long each call of a Spring bean's method takes, whether it returns or throws. Besides {@link #tags}, the timer has the tag
 * {@code error}, which is {@code true} when the method threw and {@code false} otherwise. Reading the tags is not part of the time.
 *
 * <p>
 * The time of a method that returns a {@link java.util.concurrent.CompletionStage} lasts until the stage completes. If it fails, the call
 * is an error. {@code return} in a tag is then the value that it completes with.
 *
 * <p>
 * A timer counts the calls too, so it can't be combined with {@link Counted} on the same method. Like that annotation, it works on calls
 * that go through the Spring proxy, and only on the method of the bean's class, not on that of an interface.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Timed {

    /**
     * The timer's name. Without one, it is the method's name in snake case followed by {@code _duration}, such as
     * {@code train_model_duration} for {@code trainModel}. A {@link MetricNamespace} on the bean's class goes in front of either. Each part
     * between dots starts with an ASCII letter and contains only ASCII letters, digits and underscores. Leave out the unit, which
     * Micrometer adds for Prometheus.
     */
    String value() default "";

    /**
     * Tags as {@code key=value}, where a value in braces is a path read from the call, for example <code>status={return.status}</code>. A
     * path without a value is recorded as {@code none}. Each distinct value creates more time series, so don't use values such as IDs.
     */
    String[] tags() default {};
}
