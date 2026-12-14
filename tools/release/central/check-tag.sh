#!/usr/bin/env bash
# Checks that a Maven Central publication runs on a good tag (#1510, #1634, #1673).
#
#   tools/release/central/check-tag.sh <core|mcp> <tag name> <commit sha>
#
# The kind says which workflow is asking, so each one accepts only its own tags: "core" takes
# v<x.y.z> and refuses mcp-v<x.y.z>, "mcp" takes mcp-v<x.y.z> and refuses v<x.y.z> (#1673).
#
# Core tags are v<major>.<minor>.<patch>, checked against pom.xml and release/<version>. MCP tags are
# mcp-v<major>.<minor>.<patch>, checked against mcp/pom.xml and release/mcp-<version> (the MCP module's own
# version and release branch, versioning.md section 8).
#
# 1. The tag is a final version: nothing after the patch number (so no -rc, no -alpha).
# 2. The pom.xml (core) or mcp/pom.xml (MCP) at the tagged commit has a final version equal to the tag: no -SNAPSHOT, no mismatch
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

kind=${1:?usage: check-tag.sh <core|mcp> <tag name> <commit sha>}
tag=${2:?usage: check-tag.sh <core|mcp> <tag name> <commit sha>}
sha=${3:?usage: check-tag.sh <core|mcp> <tag name> <commit sha>}
if [ "$kind" != core ] && [ "$kind" != mcp ]; then
  echo "::error::kind is '$kind'; it must be core or mcp"
  exit 1
fi

if [ "$kind" = core ] && [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  version=${tag#v}
  pomfile=pom.xml
  branch=release/$version
elif [ "$kind" = mcp ] && [[ "$tag" =~ ^mcp-v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  version=${tag#mcp-v}
  pomfile=mcp/pom.xml
  branch=release/mcp-$version
else
  echo "::error::$tag is not a final $kind tag ($([ "$kind" = core ] && echo 'v<major>.<minor>.<patch>' || echo 'mcp-v<major>.<minor>.<patch>')); release candidates and the other module's tags are not published by this workflow"
  exit 1
fi

# The project's own <version> (a direct child of <project>), read from the tagged commit, not the
# working tree. ElementTree needs no Maven and no network, so this cannot hang on a download.
pom=$(git show "$sha:$pomfile" 2>/dev/null | python3 -c '
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.stdin).getroot()
ns = root.tag[:root.tag.index("}") + 1] if root.tag.startswith("{") else ""
print((root.findtext(ns + "version") or "").strip())
') || pom=""
if [ -z "$pom" ]; then
  echo "::error::could not read the project version from $pomfile at $sha"
  exit 1
fi
if [[ "$pom" == *-SNAPSHOT ]]; then
  echo "::error::$pomfile at $sha is $pom, a snapshot; tag the release commit on $branch"
  exit 1
fi
if [ "$pom" != "$version" ]; then
  echo "::error::tag $tag but $pomfile at $sha is $pom"
  exit 1
fi

tip=$(git rev-parse --verify --quiet "refs/remotes/origin/$branch^{commit}" || true)
if [ -z "$tip" ]; then
  echo "::error::no branch origin/$branch; the release commit must be the tip of $branch"
  exit 1
fi
if [ "$tip" != "$sha" ]; then
  echo "::error::$sha is not the tip of $branch ($tip); tag the reviewed tip"
  exit 1
fi
echo "$tag ($sha) is the tip of $branch and $pomfile says $pom"
