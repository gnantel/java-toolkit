# Sourced by the Claude hooks: finds which checkout of this project (main or worktree) a path is in,
# so they act on the one being worked in and never run another repository's `just` recipes.

# Prints the root of the checkout holding the given directory; fails if it isn't one of this project's.
project_checkout_root() {
  # `git -C ""` would silently mean the current directory.
  [ -n "$1" ] || return 1
  [ "$(git_common_dir "$1")" = "$(git_common_dir "$CLAUDE_PROJECT_DIR")" ] || return 1
  git -C "$1" rev-parse --show-toplevel 2>/dev/null
}

git_common_dir() {
  git -C "$1" rev-parse --path-format=absolute --git-common-dir 2>/dev/null
}
