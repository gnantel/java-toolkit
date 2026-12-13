# java-toolkit

A toolkit of reusable Java libraries, built with Maven as sibling modules under
the `toolkit-parent` parent POM. Generated from
[project-template](https://github.com/gnantel/project-template).

## Modules

- [toolkit-lang](toolkit-lang/README.md): core Java helpers, such as `{}`-style
  message formatting and exception helpers.
- [toolkit-spring](toolkit-spring/README.md): Spring and Spring Boot extensions, such as
  `@YamlPropertySource` for YAML defaults.
- [toolkit-app-parent](toolkit-app-parent/README.md): parent POM for Spring Boot
  applications that runs them on the Log4j2 backend and bans Logback.

## Build

Requires [mise](https://mise.jdx.dev) (it provides Java, Maven, just and the linters):

```sh
mise install
lefthook install
just check
```

Run Maven directly with `mvn -f toolkit-parent <goals>`.
