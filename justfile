# Entry points shared by every project: fmt, fmt-files (format only the given files,
# ignoring other file types; used by the git and Claude Code hooks), lint (check only), test, check.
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
