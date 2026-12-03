#!/usr/bin/env bash
set -euo pipefail

check="$(dirname "$0")/check-release-version-code.sh"
export GITHUB_REPOSITORY=fixture/OpenTrack
# Fixtures for the two read-only commands used by the production check.
gh() {
  [[ "$*" == "api --paginate repos/fixture/OpenTrack/releases?per_page=100 --jq .[] | select(.draft == false) | .tag_name" ]] || return 1
  [[ "$release_tags" != "API_ERROR" ]] || return 1
  printf '%s\n' "$release_tags"
}
git() {
  [[ "$1" == show ]] || return 1
  case "$2" in
    refs/tags/v1.0.0:app/build.gradle.kts) echo "versionCode = 1" ;;
    refs/tags/v2.0.0:app/build.gradle.kts) echo "versionCode = 8" ;;
    *) return 1 ;;
  esac
}
export -f gh git
export release_tags

expect_failure() {
  if bash "$check" "$1"; then
    echo "Unexpected acceptance of versionCode $1" >&2
    exit 1
  fi
}

release_tags=""
bash "$check" 1
release_tags=$'v1.0.0\nv2.0.0'
expect_failure 2  # A release from a newer commit has already shipped versionCode 8.
expect_failure 8
bash "$check" 9
release_tags="v3.0.0"
expect_failure 9  # Missing tag or build metadata.
release_tags="API_ERROR"
expect_failure 9
echo 'Published version-code regression checks passed.'
