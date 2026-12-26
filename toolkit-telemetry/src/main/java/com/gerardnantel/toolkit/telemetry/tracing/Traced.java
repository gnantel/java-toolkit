package com.gerardnantel.toolkit.telemetry.tracing;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.CompletionStage;

/**
 * Runs each call of a Spring bean's method in a span of its own, which is a child of the current span. An exception that the method throws
 * is recorded on the span and marks it as an error.
 *
 * <p>
 * If the method returns a {@link CompletionStage}, the span ends when the stage completes, and a stage that fails marks it as an error. The
 * span is only current until the method returns.
 *
 * <p>
 * It works on calls that go through the Spring proxy, and only on the method of the bean's class, not on that of an interface.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Traced {

    /**
     * The span's name. Without one, it is the name of the class that declares the method and that of the method, such as
     * {@code Trainer.trainModel}.
     */
    String value() default "";

    /**
     * Attributes of the span as {@code key=value}, where a value in braces is a path read from the call, for example
     * <code>job={jobId}</code>. A path without a value is left off the span.
     */
    String[] tags() default {};
}
