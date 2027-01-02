#!/usr/bin/env bash
# Runs `just lint` before Claude ends its turn and reports failures back to it; reads the Stop event from stdin.
set -uo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/project-checkout.sh"

stop_event=$(cat)
already_retrying=$(jq -r '.stop_hook_active // false' <<<"$stop_event") || exit 1
[ "$already_retrying" = "true" ] && exit 0

session_directory=$(jq -r '.cwd // empty' <<<"$stop_event")
checkout_root=$(this_project_checkout_root "$session_directory") || checkout_root=$CLAUDE_PROJECT_DIR
cd "$checkout_root" || exit 1
mise exec -- just lint >&2 || exit 2
