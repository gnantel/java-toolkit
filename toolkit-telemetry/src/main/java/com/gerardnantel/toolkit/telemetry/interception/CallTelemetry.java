package com.gerardnantel.toolkit.telemetry.interception;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionStage;

/** What a telemetry annotation asks for: the tags to read from each call of an annotated method, and how to record the call. */
public interface CallTelemetry<A extends Annotation> {

    /** The annotation that marks the methods. */
    Class<A> annotationType();

    /**
     * The annotation's {@code key=value} tags. In those of a method that is declared to return a {@link CompletionStage}, {@code return} is
     * the value that the stage completes with.
     */
    List<String> tagsOf(A annotation);

    /**
     * Creates the recorder of one annotated method. It is called once per method and bean class, when the first bean of that class is
     * created.
     *
     * @param method
     *            the method that runs, which has the annotation or implements an interface method that has it
     * @param beanClass
     *            the class of the bean, which can be a subclass of the one that declares the method
     * @throws IllegalArgumentException
     *             if the annotation is invalid, which stops the bean from being created
     */
    MethodRecorder createRecorder(A annotation, Method method, Class<?> beanClass, Set<String> tagKeys);
}
