# java-toolkit

A toolkit of reusable Java libraries, built with Maven as sibling modules under
the `toolkit-parent` parent POM. Generated from
[project-template](https://github.com/gnantel/project-template).

## Build

Requires [mise](https://mise.jdx.dev) (it provides Java, Maven, just and the linters):

```sh
mise install
lefthook install
just check
```

Run Maven directly with `mvn -f toolkit-parent <goals>`.
