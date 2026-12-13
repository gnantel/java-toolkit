# java-toolkit

A toolkit of reusable Java libraries

## Commands

- Format: `just fmt`
- Lint (format check, compile with Error Prone, ast-grep rules in `rules/`): `just lint`
- Test: `just test`
- Lint and test: `just check`

Claude formats each edited file with `just fmt-files` and runs `just lint` before finishing a turn (see
`.claude/settings.json`). Both hooks run through `mise exec --`.

## Java formatting

- Spotless uses Eclipse JDT with `java-format/eclipse-jdt.prefs`, the only formatting policy.
- IntelliJ users can import the profile or use the Eclipse Code Formatter plugin for exact output.
- Use `just fmt` for the whole project or `just fmt-files <files>` for selected files.

## Length limits

`just lint` fails on functions over 50 lines and on files over 300 lines.

- Functions and files: Checkstyle `MethodLength` and `FileLength` in `checkstyle.xml`, run by Maven in the
  `validate` phase (Error Prone has no length checks).

## File headers

`just lint` fails on a source file that does not start with a comment stating its purpose.

- Checkstyle `MissingJavadocType`: a Javadoc comment on every class, interface, enum and record of any
  visibility, including in tests. Files without a type (`package-info.java`) are not checked.

## Layout

A Maven multi-module build: `toolkit-parent/pom.xml` is the parent and reactor, and each module is a
sibling directory beside it (`toolkit-<name>/`) that names it as parent with
`<relativePath>../toolkit-parent</relativePath>`. Add each new module to the parent's `<modules>` as
`../toolkit-<name>`. The `just` recipes and hooks run Maven with `-f toolkit-parent`.

`toolkit-app-parent` is the exception: a parent POM for applications that extends
`spring-boot-starter-parent`, so it gets none of `toolkit-parent`'s build config. It is in the reactor
so the build runs its Invoker tests (`src/it`, bound to the `test` phase).

Within a module, code is organized by feature, never by layer. A feature keeps its code, config
and tests together and exposes a small surface.

- `toolkit-<name>/src/main/java/com/gerardnantel/toolkit/<name>/<feature>/`: one package per feature
- `toolkit-<name>/src/test/java/com/gerardnantel/toolkit/<name>/<feature>/`: that feature's tests
