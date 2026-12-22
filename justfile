# Entry points shared by every project: fmt, fmt-files (format only the given files,
# ignoring other file types; used by the git and Claude hooks), lint (check only), test, check.
# `dev` is defined only by variants that have something to run.

fmt:
    mvn -B -q -f toolkit-parent spotless:apply

[positional-arguments]
@fmt-files *files:
    count=$#; \
    for file in "$@"; do case "$file" in *.java) set -- "$@" "$file" ;; esac; done; \
    shift "$count"; \
    [ "$#" -eq 0 ] || java-format/format-java.sh "$@"

lint:
    ast-grep scan
    mvn -B -q -f toolkit-parent spotless:check test-compile

test:
    mvn -B -q -f toolkit-parent test

# Unlike the shared `check: lint test`, one Maven run avoids paying Maven's startup twice.
check:
    ast-grep scan
    mvn -B -q -f toolkit-parent spotless:check test

project-version:
    @mvn -q -N -f toolkit-parent org.apache.maven.plugins:maven-help-plugin:3.5.2:evaluate -Dexpression=project.version -DforceStdout

# Not `versions:set`: it misses the Invoker projects in src/it, which name toolkit-app-parent's version.
set-version version:
    git ls-files '*pom.xml' | xargs sed -i "s|<version>$(just project-version)</version>|<version>{{version}}</version>|"
