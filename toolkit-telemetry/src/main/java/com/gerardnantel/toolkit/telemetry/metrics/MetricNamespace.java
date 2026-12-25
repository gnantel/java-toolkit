package com.gerardnantel.toolkit.telemetry.metrics;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Prefixes the names of all the metrics that the methods of a Spring bean's class record, so that methods of the same name in other classes
 * don't share them.
 *
 * <p>
 * Subclasses inherit it and can set their own. The namespace is that of the bean's class, also for a method inherited from a superclass.
 */
@Documented
@Inherited
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface MetricNamespace {

    /**
     * The prefix, which a dot separates from the metric's name: {@code training} gives {@code training.train_model}. It can have several
     * parts separated by dots, each an ASCII letter followed by ASCII letters, digits or underscores.
     */
    String value();
}
