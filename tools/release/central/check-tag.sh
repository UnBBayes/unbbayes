#!/usr/bin/env bash
# Checks that a Maven Central publication of core runs on a good tag (#1510, #1634).
#
#   tools/release/central/check-tag.sh <tag name> <commit sha>
#
# 1. The tag is a final core version: v<major>.<minor>.<patch>, nothing after (so no -rc, no -alpha).
# 2. The pom.xml at the tagged commit has a final version equal to the tag: no -SNAPSHOT, no mismatch
#    (v4.49.0 once pointed at main, whose pom said 4.49.0-SNAPSHOT: UnBBayes#1032).
# 3. The tagged commit is the tip of origin/release/<version>, the branch the release commit was
#    reviewed on (versioning.md section 4). A commit that is merely reachable from main or from a
#    release branch is not enough: it may be an older or a newer commit than the reviewed one.
#
# It reads remote-tracking refs, so fetch them first:
#   git fetch --no-tags origin '+refs/heads/main:refs/remotes/origin/main' \
#       '+refs/heads/release/*:refs/remotes/origin/release/*'
# Exit 0 when all three hold; otherwise exit 1 with a `::error::` line that names the reason.
set -euo pipefail

tag=${1:?usage: check-tag.sh <tag name> <commit sha>}
sha=${2:?usage: check-tag.sh <tag name> <commit sha>}

if ! [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "::error::$tag is not a final core tag (v<major>.<minor>.<patch>); release candidates are not published to Central"
  exit 1
fi
version=${tag#v}

# The project's own <version> (a direct child of <project>), read from the tagged commit, not the
# working tree. ElementTree needs no Maven and no network, so this cannot hang on a download.
pom=$(git show "$sha:pom.xml" 2>/dev/null | python3 -c '
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.stdin).getroot()
ns = root.tag[:root.tag.index("}") + 1] if root.tag.startswith("{") else ""
print((root.findtext(ns + "version") or "").strip())
') || pom=""
if [ -z "$pom" ]; then
  echo "::error::could not read the project version from pom.xml at $sha"
  exit 1
fi
if [[ "$pom" == *-SNAPSHOT ]]; then
  echo "::error::pom.xml at $sha is $pom, a snapshot; tag the release commit on release/$version"
  exit 1
fi
if [ "$pom" != "$version" ]; then
  echo "::error::tag $tag but pom.xml at $sha is $pom"
  exit 1
fi

tip=$(git rev-parse --verify --quiet "refs/remotes/origin/release/$version^{commit}" || true)
if [ -z "$tip" ]; then
  echo "::error::no branch origin/release/$version; the release commit must be the tip of release/$version"
  exit 1
fi
if [ "$tip" != "$sha" ]; then
  echo "::error::$sha is not the tip of release/$version ($tip); tag the reviewed tip"
  exit 1
fi
echo "$tag ($sha) is the tip of release/$version and pom.xml says $pom"
