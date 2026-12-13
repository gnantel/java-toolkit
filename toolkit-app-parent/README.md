# toolkit-app-parent

Parent POM for Spring Boot applications. It runs them on the Log4j2 backend and
fails the build if Logback comes back. It is meant for applications, not for the
toolkit's library modules.

## Adopting it

Use it as the application's parent in place of `spring-boot-starter-parent`,
which it extends:

```xml
<parent>
  <groupId>com.gerardnantel</groupId>
  <artifactId>toolkit-app-parent</artifactId>
  <version><!-- toolkit version --></version>
  <relativePath/>
</parent>
```

Then declare starters as usual. Don't add `spring-boot-starter-log4j2` or
exclude `spring-boot-starter-logging`: the parent does both.

## How it works

- It adds `spring-boot-starter-log4j2` to every application.
- It excludes `spring-boot-starter-logging` from `spring-boot-starter` in
  `<dependencyManagement>`, so the exclusion holds wherever `spring-boot-starter`
  appears in the tree, including when the application declares it itself. An
  exclusion in a dependency's POM would only hold through Maven's nearest-wins
  rule, and Maven 3 ignores exclusions in an imported BOM.
- A Maven Enforcer rule bans `ch.qos.logback`. With both backends on the
  classpath, Spring Boot picks Logback without a warning, so a dependency that
  brings Logback fails the build instead. Exclude Logback from that dependency.

The Invoker tests in `src/it` run with the toolkit's tests. They check an
application on `spring-boot-starter-web` and one that declares
`spring-boot-starter` directly, and that adding `logback-classic` fails the build.
