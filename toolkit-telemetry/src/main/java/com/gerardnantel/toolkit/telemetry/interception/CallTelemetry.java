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

    /** The annotation's {@code key=value} tags. */
    List<String> tagsOf(A annotation);

    /**
     * Whether a call of a method that returns a {@link CompletionStage} ends when the stage completes, rather than when the method returns.
     * The stage decides on which thread the call is then recorded: usually the one that completes it, or the calling thread if it is
     * already complete. In a tag, {@code return} is the value it completes with.
     */
    boolean awaitsCompletion();

    /**
     * Creates the recorder of one annotated method. It is called once per method and bean class, when the first bean of that class is
     * created.
     *
     * @param beanClass
     *            the class of the bean, which can be a subclass of the one that declares the method
     * @throws IllegalArgumentException
     *             if the annotation is invalid, which stops the bean from being created
     */
    MethodRecorder createRecorder(A annotation, Method method, Class<?> beanClass, Set<String> tagKeys);
}
