#!/usr/bin/env bash
set -euo pipefail

version_code="${1:?Pass the candidate version code}"
[[ "$version_code" =~ ^[1-9][0-9]*$ ]] || { echo "Invalid candidate version code." >&2; exit 1; }
# Fetch every published release, including prereleases. git history alone misses
# newer APKs when a maintainer tags an older default-branch commit.
published_tags="$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[] | select(.draft == false) | .tag_name')"
while IFS= read -r tag; do
  [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || continue
  published_code="$(git show "refs/tags/$tag:app/build.gradle.kts" | sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p')"
  if [[ ! "$published_code" =~ ^[1-9][0-9]*$ ]]; then
    echo "Could not read the published versionCode for $tag." >&2
    exit 1
  fi
  if (( 10#$version_code <= 10#$published_code )); then
    echo "versionCode $version_code must be greater than $published_code from published release $tag." >&2
    exit 1
  fi
done <<< "$published_tags"
