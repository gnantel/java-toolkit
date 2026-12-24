package com.gerardnantel.toolkit.telemetry.tags;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static org.apache.commons.lang3.StringUtils.containsAny;
import static org.apache.commons.lang3.StringUtils.containsWhitespace;
import static org.apache.commons.lang3.StringUtils.removeEnd;
import static org.apache.commons.lang3.StringUtils.split;
import static org.apache.commons.lang3.StringUtils.substringAfter;
import static org.apache.commons.lang3.StringUtils.substringBefore;

import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Literal;
import com.gerardnantel.toolkit.telemetry.tags.TagExpression.TagPath;
import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Step;
import com.gerardnantel.toolkit.telemetry.tags.TagExpression.Value;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses {@code key=value} tags, where a value in braces is a path such as <code>{+this.config.retries}</code>. */
final class TagParser {
    private static final String CALL_SUFFIX = "()";
    private static final String NAME_REGEX = "\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*";
    private static final Pattern PATH_PATTERN = Pattern.compile(
            "\\{(?<timing>[+-]?)(?<root>" + NAME_REGEX + ")(?<steps>(?:\\." + NAME_REGEX + "(?:\\(\\))?)*)}"
    );

    private TagParser() {
    }

    static TagExpression parse(String tag) {
        return new TagExpression(parseKey(tag), parseValue(substringAfter(tag, "=")));
    }

    private static String parseKey(String tag) {
        String key = substringBefore(tag, "=");
        if (key.equals(tag)) {
            throw newIllegalArgument("expected key=value");
        }
        if (key.isEmpty() || containsWhitespace(key)) {
            throw newIllegalArgument("the key must not be empty or contain spaces");
        }
        return key;
    }

    private static Value parseValue(String value) {
        if (containsAny(value, '{', '}')) {
            return parsePath(value);
        }
        return new Literal(value);
    }

    private static TagPath parsePath(String value) {
        Matcher matcher = PATH_PATTERN.matcher(value);
        if (matcher.matches()) {
            return createPath(matcher.group("timing"), matcher.group("root"), matcher.group("steps"));
        }
        throw newIllegalArgument(
                "expected a single path in braces and no other text, made of a parameter, this or return, then properties or method() calls"
        );
    }

    private static TagPath createPath(String timing, String root, String steps) {
        boolean isReturnValue = root.equals(TagPath.RETURN_VALUE);
        if (isReturnValue && timing.equals("-")) {
            throw newIllegalArgument("the return value can't be read before the call");
        }
        return new TagPath(root, parseSteps(steps), isReturnValue || timing.equals("+"));
    }

    private static List<Step> parseSteps(String steps) {
        return Arrays.stream(split(steps, '.')).map(TagParser::parseStep).toList();
    }

    private static Step parseStep(String step) {
        return new Step(removeEnd(step, CALL_SUFFIX), step.endsWith(CALL_SUFFIX));
    }
}
