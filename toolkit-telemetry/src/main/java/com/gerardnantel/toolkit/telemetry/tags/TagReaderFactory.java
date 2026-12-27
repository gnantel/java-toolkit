package com.gerardnantel.toolkit.telemetry.tags;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.asIllegalArgument;
import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Prepares the readers of a method's telemetry tags. Parsing and reflection happen here, once per method, so that calls do no lookup. The
 * exception is a step after a value that is only known to be an {@link Object}, such as an element of a raw list, which is looked up during
 * a call, once per class of value.
 */
public final class TagReaderFactory {
    private final TaggedMethod taggedMethod;
    private final PathCompiler pathCompiler;
    private final Set<String> usedKeys = new HashSet<>();

    private TagReaderFactory(TaggedMethod taggedMethod, boolean isStageAwaited) {
        this.taggedMethod = taggedMethod;
        this.pathCompiler = new PathCompiler(taggedMethod, isStageAwaited);
    }

    /**
     * Prepares one reader per {@code key=value} tag, in the given order.
     *
     * @throws IllegalArgumentException
     *             if a tag is malformed, repeats a key or refers to something that doesn't exist
     */
    public static List<TagReader> prepare(TaggedMethod taggedMethod, List<String> tags) {
        return new TagReaderFactory(taggedMethod, false).prepareAll(tags);
    }

    private List<TagReader> prepareAll(List<String> tags) {
        return tags.stream().map(this::prepareTag).toList();
    }

    private TagReader prepareTag(String tag) {
        try {
            TagExpression expression = TagParser.parse(tag);
            claimKey(expression.key());
            return createReader(expression);
        } catch (IllegalArgumentException e) {
            throw asIllegalArgument(e, "Invalid tag \"{}\" on {}: {}", tag, taggedMethod, e.getMessage());
        }
    }

    private void claimKey(String key) {
        boolean isNewKey = usedKeys.add(key);
        if (isNewKey) {
            return;
        }
        throw newIllegalArgument("the key \"{}\" is already used", key);
    }

    private TagReader createReader(TagExpression expression) {
        Method method = taggedMethod.implementation();
        return switch (expression.value()) {
            case TagExpression.Literal literal ->
                new TagReader(expression.key(), false, PathCompiler.compileLiteral(literal), method);
            case TagExpression.TagPath path -> new TagReader(expression.key(), path.isReadAfterCall(), pathCompiler.compile(path), method);
        };
    }

    /**
     * Prepares the tags of a method that {@link ReturnedStageInspector#returnsStage returns a stage}, like {@link #prepare}, except that
     * {@code return} is the value that the stage completes with. It is checked against the stage's type argument.
     */
    public static List<TagReader> prepareForCompletion(TaggedMethod taggedMethod, List<String> tags) {
        return new TagReaderFactory(taggedMethod, true).prepareAll(tags);
    }
}
