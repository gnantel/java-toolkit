package com.gerardnantel.toolkit.telemetry.metrics;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Counts the calls of a Spring bean's method, once per call that returns or throws. Besides {@link #tags}, the counter has the tag
 * {@code error}, which is {@code true} when the method threw and {@code false} otherwise.
 *
 * <p>
 * A call of a method that returns a {@link java.util.concurrent.CompletionStage} counts when the stage completes, as an error if it fails.
 * {@code return} in a tag is then the value that it completes with.
 *
 * <p>
 * It works on calls that go through the Spring proxy, and only on the method of the bean's class, not on that of an interface.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Counted {

    /**
     * The counter's name. Without one, it is the method's name in snake case, such as {@code train_model} for {@code trainModel}. A
     * {@link MetricNamespace} on the bean's class goes in front of either. Each part between dots starts with an ASCII letter and contains
     * only ASCII letters, digits and underscores. Leave out the suffix {@code _total}, which Micrometer adds for Prometheus.
     */
    String value() default "";

    /**
     * Tags as {@code key=value}, where a value in braces is a path read from the call, for example <code>status={return.status}</code>. A
     * path without a value is recorded as {@code none}. Each distinct value creates another time series, so don't use values such as IDs.
     */
    String[] tags() default {};
}
