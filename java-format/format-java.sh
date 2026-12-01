#!/usr/bin/env bash
# Formats selected Java files through the repository's Spotless configuration.
# Spotless splits spotlessFiles on every comma, so commas in paths are passed as the regex \x2c.
set -euo pipefail

project_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
pom="$project_root/toolkit-parent/pom.xml"

main() {
  [ "$#" -gt 0 ] || exit 0

  local patterns
  patterns=$(file_patterns "$@")
  cd "$project_root"
  mvn -B -q -f "$pom" -DspotlessFiles="$patterns" spotless:apply
}

file_patterns() {
  local file absolute_file_path regex_comma='\E\x2c\Q'
  local -a patterns=()
  for file in "$@"; do
    absolute_file_path="$(cd "$(dirname "$file")" && pwd)/$(basename "$file")"
    patterns+=("\\Q${absolute_file_path//,/$regex_comma}\\E")
  done
  local IFS=,
  echo "${patterns[*]}"
}

main "$@"
