#!/usr/bin/env bash
# Checks that a Maven Central publication runs on a good tag (#1510, #1634, #1673).
#
#   tools/release/central/check-tag.sh <core|mcp|learning|plugins> <tag name> <commit sha>
#
# The kind says which workflow is asking, so each one accepts only its own tags: "core" takes
# v<x.y.z> and refuses mcp-v<x.y.z>, "mcp" takes mcp-v<x.y.z> and refuses v<x.y.z> (#1673),
# "learning" takes only learning-v<x.y.z> (#1482), and "plugins" takes only the Plug-ins team's
# plugins-v<core x.y.z>-p<n> (#2040).
#
# Core tags are v<major>.<minor>.<patch>, checked against pom.xml and release/<version>. MCP tags are
# mcp-v<major>.<minor>.<patch>, checked against mcp/pom.xml and release/mcp-<version> (the MCP module's own
# version and release branch, versioning.md section 8). Learning tags are learning-v<major>.<minor>.<patch>,
# checked against modules/unbbayes.learning/pom.xml and release/learning-<version>.
# Plug-ins tags are plugins-v<x.y.z>-p<n>, a team release on core <x.y.z> (as plugins-v4.49.0-p1): there is no
# single pom, so step 2 checks every module that tools/release/central/plugins.txt lists at the tagged commit:
# each has a final version and pins the tag's core (its unbbayes.core.release property). The branch is
# release/plugins-<x.y.z>-p<n>.
#
# 1. The tag is a final version: nothing after the patch number (so no -rc, no -alpha).
# 2. The pom.xml (core), mcp/pom.xml (MCP) or modules/unbbayes.learning/pom.xml (Learning) at the tagged commit has a final version equal to the tag: no -SNAPSHOT, no mismatch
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

usage='usage: check-tag.sh <core|mcp|learning|plugins> <tag name> <commit sha>'
kind=${1:?$usage}
tag=${2:?$usage}
sha=${3:?$usage}
case "$kind" in
  core) form='v<major>.<minor>.<patch>' ;;
  mcp) form='mcp-v<major>.<minor>.<patch>' ;;
  learning) form='learning-v<major>.<minor>.<patch>' ;;
  plugins) form='plugins-v<core major>.<minor>.<patch>-p<n>' ;;
  *) echo "::error::kind is '$kind'; it must be core, mcp, learning or plugins"; exit 1 ;;
esac

if [ "$kind" = core ] && [[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  version=${tag#v}
  pomfile=pom.xml
  branch=release/$version
elif [ "$kind" = mcp ] && [[ "$tag" =~ ^mcp-v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  version=${tag#mcp-v}
  pomfile=mcp/pom.xml
  branch=release/mcp-$version
elif [ "$kind" = learning ] && [[ "$tag" =~ ^learning-v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  version=${tag#learning-v}
  pomfile=modules/unbbayes.learning/pom.xml
  branch=release/learning-$version
elif [ "$kind" = plugins ] && [[ "$tag" =~ ^plugins-v([0-9]+\.[0-9]+\.[0-9]+)-p([0-9]+)$ ]]; then
  version=${BASH_REMATCH[1]}
  pomfile=""
  branch=release/${tag#plugins-v}
  branch=release/plugins-${branch#release/}
else
  echo "::error::$tag is not a final $kind tag ($form); release candidates and the other modules' tags are not published by this workflow"
  exit 1
fi

# Plug-ins: every listed module at the tagged commit is final and pins this tag's core.
if [ "$kind" = plugins ]; then
  list=$(git show "$sha:tools/release/central/plugins.txt" 2>/dev/null | sed 's/#.*//' | tr -d ' \t\r' | grep -v '^$' || true)
  if [ -z "$list" ]; then
    echo "::error::tools/release/central/plugins.txt at $sha lists no module"
    exit 1
  fi
  for m in $list; do
    read -r mv mcore < <(git show "$sha:$m/pom.xml" 2>/dev/null | python3 -c '
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.stdin).getroot()
ns = root.tag[:root.tag.index("}") + 1] if root.tag.startswith("{") else ""
v = (root.findtext(ns + "version") or "").strip() or "-"
c = (root.findtext(ns + "properties/" + ns + "unbbayes.core.release") or "").strip() or "-"
print(v, c)
' || echo "- -")
    if [ "$mv" = - ]; then
      echo "::error::could not read the project version from $m/pom.xml at $sha"
      exit 1
    fi
    if [[ "$mv" == *-SNAPSHOT ]]; then
      echo "::error::$m/pom.xml at $sha is $mv, a snapshot; the release commit gives each listed plug-in a final version"
      exit 1
    fi
    if [ "$mcore" != "$version" ]; then
      echo "::error::tag $tag is on core $version but $m/pom.xml at $sha pins core $mcore"
      exit 1
    fi
  done
  pom="$version"
  pomfile="tools/release/central/plugins.txt"
fi

# The project's own <version> (a direct child of <project>), read from the tagged commit, not the
# working tree. ElementTree needs no Maven and no network, so this cannot hang on a download.
[ "$kind" = plugins ] || pom=$(git show "$sha:$pomfile" 2>/dev/null | python3 -c '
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
