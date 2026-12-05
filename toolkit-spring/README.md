# toolkit-spring

Spring and Spring Boot extensions.

## `@YamlPropertySource`

Loads a YAML file into the Spring `Environment`, the way `@PropertySource` loads a
`.properties` file. It lets a feature keep its default settings in YAML next to
its code:

```java
@Configuration
@EnableConfigurationProperties(OrderSettings.class)
@YamlPropertySource("classpath:com/example/orders/orders.defaults.yaml")
class OrderConfiguration {}
```

- A location without a prefix is also read from the classpath.
- Files that don't end in `.yml` or `.yaml` are read as properties files.
- A multi-document YAML file is loaded as one source, with later documents
  overriding earlier ones, as in Spring Boot's own config files.
- These are defaults: like any `@PropertySource`, they rank below the
  application's own configuration (`application.yaml`, environment variables,
  command-line arguments), which overrides them.
