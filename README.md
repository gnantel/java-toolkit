# java-toolkit

A toolkit of reusable Java libraries, built with Maven as sibling modules under
the `toolkit-parent` parent POM. Generated from
[project-template](https://github.com/gnantel/project-template).

## Modules

- [toolkit-lang](toolkit-lang/README.md): core Java helpers, such as `{}`-style
  message formatting and exception helpers.
- [toolkit-log4j2](toolkit-log4j2/README.md): structured logging through the Log4j2 API,
  such as an operation logger that reports progress as structured events.
- [toolkit-spring](toolkit-spring/README.md): Spring and Spring Boot extensions, such as
  `@YamlPropertySource` for YAML defaults.
- [toolkit-telemetry](toolkit-telemetry/README.md): telemetry annotations for Spring beans, such
  as `@Counted`, with tags read from the method call.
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

## Release

Releases go to Maven Central under `com.gerardnantel`. Every module takes its
version from `revision` in `.mvn/maven.config`, which on `main` is always the next
release's version with `-SNAPSHOT`. The Release workflow drops the suffix, and
fails if the tag doesn't match.

1. From an up-to-date `main` at `<version>-SNAPSHOT`, push the tag:
   `git tag v<version>`, then `git push origin v<version>`. The workflow runs the
   checks, then signs and uploads the modules.
2. Check the validated deployment in the
   [Central portal](https://central.sonatype.com/publishing/deployments) and
   publish it there, or drop it. A published version can't be changed or deleted.
3. Set `revision` to `<next>-SNAPSHOT` in a pull request.

The workflow reads these GitHub Actions secrets:

- `CENTRAL_USERNAME` and `CENTRAL_PASSWORD`: a Central portal user token.
- `GPG_PRIVATE_KEY` and `GPG_PASSPHRASE`: the signing key, ASCII-armored, whose
  public key is on a key server Central reads, such as `keyserver.ubuntu.com`.

## License

[Apache License 2.0](LICENSE)
