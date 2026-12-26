package com.gerardnantel.toolkit.telemetry.metrics;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.splitByCharacterTypeCamelCase;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Names the metrics of annotated methods, within the {@link MetricNamespace} of the bean's class if it has one. Prometheus would replace
 * characters it doesn't support, which can make two names the same and lose one of the metrics, so such names are rejected.
 */
final class MetricNameResolver {
    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z]\\w*(\\.[A-Za-z]\\w*)*");

    private MetricNameResolver() {
    }

    static String nameOf(String explicitName, Method method, String defaultNameSuffix, Class<?> beanClass) {
        String name = defaultIfBlank(explicitName, defaultName(method) + defaultNameSuffix);
        MetricNamespace namespace = beanClass.getAnnotation(MetricNamespace.class);
        return requireValid(namespace == null ? name : prefixOf(namespace, beanClass) + name);
    }

    private static String defaultName(Method method) {
        String snakeCaseName = String.join("_", splitByCharacterTypeCamelCase(method.getName())).replaceAll("_+", "_");
        return snakeCaseName.toLowerCase(Locale.ROOT);
    }

    private static String prefixOf(MetricNamespace namespace, Class<?> beanClass) {
        if (isBlank(namespace.value())) {
            throw newIllegalArgument("the @MetricNamespace of {} is blank", beanClass);
        }
        return namespace.value() + ".";
    }

    private static String requireValid(String fullName) {
        if (isInvalid(fullName)) {
            throw newIllegalArgument(
                    "the metric name \"{}\" is invalid: each part between dots must start with an ASCII letter and contain only ASCII letters, "
                            + "digits and underscores. If the method's name doesn't fit, give the metric an explicit name",
                    fullName
            );
        }
        return fullName;
    }

    private static boolean isInvalid(String fullName) {
        return !VALID_NAME.matcher(fullName).matches();
    }
}
