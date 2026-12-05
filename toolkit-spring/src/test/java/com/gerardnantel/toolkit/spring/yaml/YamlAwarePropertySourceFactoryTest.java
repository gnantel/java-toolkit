package com.gerardnantel.toolkit.spring.yaml;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.ResourcePropertySource;

/** Tests which property source the factory creates for each kind of resource, and how it names it. */
class YamlAwarePropertySourceFactoryTest {
    private final YamlAwarePropertySourceFactory factory = new YamlAwarePropertySourceFactory();

    @Test
    void readsSingleDocumentYaml() throws IOException {
        assertReadsSingleDocument("test.yaml");
    }

    @Test
    void readsSingleDocumentYml() throws IOException {
        assertReadsSingleDocument("test.yml");
    }

    private void assertReadsSingleDocument(String fileName) throws IOException {
        PropertySource<?> propertySource = createPropertySource("name", fileName);

        assertThat(propertySource).isInstanceOf(MapPropertySource.class);
        assertThat(propertySource.getProperty("key.sub1")).hasToString("value1");
        assertThat(propertySource.getProperty("key.sub2")).hasToString("value2");
    }

    @Test
    void combinesMultiDocumentYamlIntoOneSource() throws IOException {
        PropertySource<?> propertySource = createPropertySource("name", "multi.yaml");

        assertThat(propertySource).isInstanceOf(CompositePropertySource.class);
        assertThat(propertySource.getProperty("key1.sub1")).hasToString("value1");
        assertThat(propertySource.getProperty("key1.sub2")).hasToString("value2");
        assertThat(propertySource.getProperty("key2.sub3")).hasToString("value3");
        assertThat(propertySource.getProperty("key2.sub4")).hasToString("value4");
    }

    @Test
    void letsLaterYamlDocumentsOverrideEarlierOnes() throws IOException {
        assertThat(createPropertySource("name", "multi.yaml").getProperty("shared"))
                .hasToString("second");
    }

    @Test
    void usesTheProvidedName() throws IOException {
        assertThat(createPropertySource("name", "test.yaml").getName()).isEqualTo("name");
    }

    @Test
    void namesSourceAfterResourceDescriptionWhenNoNameIsProvided() throws IOException {
        assertThat(createPropertySource(null, "test.yaml").getName())
                .isEqualTo("class path resource [com/gerardnantel/toolkit/spring/yaml/test.yaml]");
    }

    @Test
    void namesSourceAfterResourceDescriptionWhenTheNameIsBlank() throws IOException {
        assertThat(createPropertySource(" ", "test.yaml").getName())
                .isEqualTo("class path resource [com/gerardnantel/toolkit/spring/yaml/test.yaml]");
    }

    @Test
    void namesSourceAfterResourceObjectWhenItHasNoDescription() throws IOException {
        Resource resource = new UndescribedClassPathResource("test.yaml");

        PropertySource<?> propertySource = factory.createPropertySource(null, new EncodedResource(resource));

        assertThat(propertySource.getName()).startsWith(UndescribedClassPathResource.class.getSimpleName() + "@");
    }

    @Test
    void readsOtherResourcesAsProperties() throws IOException {
        PropertySource<?> propertySource = createPropertySource(null, "test.properties");

        assertThat(propertySource).isInstanceOf(ResourcePropertySource.class);
        assertThat(propertySource.getProperty("key.sub1")).isEqualTo("value1");
        assertThat(propertySource.getProperty("key.sub2")).isEqualTo("value2");
    }

    private PropertySource<?> createPropertySource(@Nullable String name, String fileName) throws IOException {
        Resource resource = new ClassPathResource(fileName, getClass());
        return factory.createPropertySource(name, new EncodedResource(resource));
    }

    /** A class path resource with an empty description. */
    private static final class UndescribedClassPathResource extends ClassPathResource {
        UndescribedClassPathResource(String fileName) {
            super(fileName, YamlAwarePropertySourceFactoryTest.class);
        }

        @Override
        public String getDescription() {
            return "";
        }
    }
}
