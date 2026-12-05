package com.gerardnantel.toolkit.spring.yaml;

import static org.apache.commons.lang3.StringUtils.isNotBlank;

import java.io.IOException;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.DefaultPropertySourceFactory;
import org.springframework.core.io.support.EncodedResource;

/**
 * Creates the property sources of {@link YamlPropertySource}: YAML resources through Spring Boot's YAML loader, any other resource as a
 * properties file. A multi-document YAML file becomes one composite source in which, as in Spring Boot's own config files, later documents
 * override earlier ones.
 */
final class YamlAwarePropertySourceFactory extends DefaultPropertySourceFactory {
    @Override
    public PropertySource<?> createPropertySource(@Nullable String name, EncodedResource encodedResource)
            throws IOException {
        Resource resource = encodedResource.getResource();
        if (!isYaml(resource)) {
            return super.createPropertySource(name, encodedResource);
        }
        return createYamlPropertySource(nameOrDefault(name, resource), resource);
    }

    private static boolean isYaml(Resource resource) {
        String fileName = resource.getFilename();
        return fileName != null && (fileName.endsWith(".yml") || fileName.endsWith(".yaml"));
    }

    private static String nameOrDefault(@Nullable String name, Resource resource) {
        if (isNotBlank(name)) {
            return name;
        }
        String description = resource.getDescription();
        if (isNotBlank(description)) {
            return description;
        }
        return resource.getClass().getSimpleName() + "@" + System.identityHashCode(resource);
    }

    private static PropertySource<?> createYamlPropertySource(String name, Resource resource) throws IOException {
        List<PropertySource<?>> documents = new YamlPropertySourceLoader().load(name, resource);
        if (documents.size() == 1) {
            return documents.get(0);
        }
        CompositePropertySource composite = new CompositePropertySource(name);
        documents.forEach(composite::addFirstPropertySource);
        return composite;
    }
}
