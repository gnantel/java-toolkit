package com.gerardnantel.toolkit.telemetry.tags;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;

import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionStage;

/**
 * Prepares the readers of a method's telemetry tags. Parsing and reflection happen here, once per method, so that calls do no lookup. The
 * exception is a step after a value that is only known to be an {@link Object}, such as an element of a raw list, which is looked up during
 * a call, once per class of value.
 */
public final class TagReaders {
    private TagReaders() {
    }

    /** Whether the method is declared to return a {@link CompletionStage} when it is called on instances of the bean's class. */
    public static boolean returnsStage(Method method, Class<?> beanClass) {
        Type returnType = DeclaredTypes.resolve(method.getGenericReturnType(), beanClass, method.getDeclaringClass());
        return DeclaredTypes.isAtLeastAsSpecific(returnType, CompletionStage.class);
    }

    /**
     * Prepares one reader per {@code key=value} tag, in the given order.
     *
     * @param method
     *            the method the tags describe, compiled with {@code -parameters} if a tag refers to a parameter
     * @param beanClass
     *            the class of the instances the method is called on, which {@code this} refers to
     * @throws IllegalArgumentException
     *             if a tag is malformed, repeats a key or refers to something that doesn't exist
     */
    public static List<TagReader> prepare(Method method, Class<?> beanClass, List<String> tags) {
        return prepareAll(new PathCompiler(method, beanClass, false), method, tags);
    }

    private static List<TagReader> prepareAll(PathCompiler compiler, Method method, List<String> tags) {
        Set<String> usedKeys = new HashSet<>();
        return tags.stream().map(tag -> prepareTag(compiler, usedKeys, method, tag)).toList();
    }

    private static TagReader prepareTag(PathCompiler compiler, Set<String> usedKeys, Method method, String tag) {
        try {
            TagExpression expression = TagParser.parse(tag);
            claimKey(usedKeys, expression.key());
            return createReader(compiler, expression, method);
        } catch (IllegalArgumentException e) {
            throw asIllegalArgument(e, "Invalid tag \"{}\" on {}: {}", tag, method, e.getMessage());
        }
    }

    private static void claimKey(Set<String> usedKeys, String key) {
        boolean isNewKey = usedKeys.add(key);
        if (isNewKey) {
            return;
        }
        throw newIllegalArgument("the key \"{}\" is already used", key);
    }

    private static TagReader createReader(PathCompiler compiler, TagExpression expression, Method method) {
        return switch (expression.value()) {
            case TagExpression.Literal literal ->
                new TagReader(expression.key(), false, PathCompiler.compileLiteral(literal), method);
            case TagExpression.TagPath path -> new TagReader(expression.key(), path.isReadAfterCall(), compiler.compile(path), method);
        };
    }

    /**
     * Prepares the tags of a method that {@link #returnsStage returns a stage}, like {@link #prepare}, except that {@code return} is the
     * value that the stage completes with. It is checked against the stage's type argument.
     */
    public static List<TagReader> prepareForCompletion(Method method, Class<?> beanClass, List<String> tags) {
        return prepareAll(new PathCompiler(method, beanClass, true), method, tags);
    }
}
