#!/usr/bin/env bash
# Formats the file Claude just edited through `just fmt-files`; reads the PostToolUse event from stdin.
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/project-checkout.sh"

edited_file=$(jq -r '.tool_input.file_path // empty')
[ -n "$edited_file" ] && [ -f "$edited_file" ] || exit 0

checkout_root=$(this_project_checkout_root "$(dirname "$edited_file")") || exit 0
cd "$checkout_root"
mise exec -- just fmt-files "$edited_file"
