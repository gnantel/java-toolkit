package com.gerardnantel.toolkit.telemetry.metrics;

import static com.gerardnantel.toolkit.lang.exceptions.ExceptionUtils.newIllegalArgument;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.splitByCharacterTypeCamelCase;

import java.lang.reflect.Method;
import java.util.Locale;

/** Names the metrics of annotated methods, within the {@link MetricNamespace} of the bean's class if it has one. */
final class MetricNames {
    private MetricNames() {
    }

    static String nameOf(String explicitName, Method method, Class<?> beanClass) {
        String name = defaultIfBlank(explicitName, defaultName(method));
        MetricNamespace namespace = beanClass.getAnnotation(MetricNamespace.class);
        return namespace == null ? name : prefixOf(namespace, beanClass) + name;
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
}
