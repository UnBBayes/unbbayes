#!/usr/bin/env bash
# Checks that a Maven Central publication of core runs on a good tag (#1510).
#
#   tools/release/central/check-tag.sh <tag name> <commit sha>
#
# 1. The tag is a final core version: v<major>.<minor>.<patch>, nothing after (so no -rc, no -alpha).
# 2. The tagged commit is reachable from origin/main or from an origin/release/* branch. A release is
#    cut on a release/* branch (versioning.md section 4), whose version commit is not on main.
#
# It reads remote-tracking refs, so fetch them first:
#   git fetch --no-tags origin '+refs/heads/main:refs/remotes/origin/main' \
#       '+refs/heads/release/*:refs/remotes/origin/release/*'
# Exit 0 when both hold; otherwise exit 1 with a `::error::` line that names the reason.
set -euo pipefail

tag=${1:?usage: check-tag.sh <tag name> <commit sha>}
sha=${2:?usage: check-tag.sh <tag name> <commit sha>}

if ! [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "::error::$tag is not a final core tag (v<major>.<minor>.<patch>); release candidates are not published to Central"
  exit 1
fi

if git merge-base --is-ancestor "$sha" refs/remotes/origin/main 2>/dev/null; then
  echo "$tag ($sha) is on main"
  exit 0
fi
while read -r ref; do
  if git merge-base --is-ancestor "$sha" "$ref" 2>/dev/null; then
    echo "$tag ($sha) is on ${ref#refs/remotes/}"
    exit 0
  fi
done < <(git for-each-ref --format='%(refname)' 'refs/remotes/origin/release/*')

echo "::error::$sha is on neither main nor a release/* branch; tag a reviewed commit"
exit 1
