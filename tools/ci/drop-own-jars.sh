#!/usr/bin/env bash
# Drops the UnBBayes artifacts that a build installed itself from a runner's Maven repository (#2743).
#
# The Maven cache is saved by main, after jobs that ran `mvn install`. A pull request's job that restored main's own
# jars could then build a module against main's copy of a sibling instead of the pull request's code: with `-pl` and
# no `-am`, Maven takes the sibling from the local repository without a word. Without the cached copy the same mistake
# fails with "Could not find artifact". maven-setup runs this on the restored cache, maven-cache-save before a save.
#
# Dropped, under org/unbbayes only: every -SNAPSHOT version, and any version that was installed here instead of
# downloaded (`>=` in Maven's _remote.repositories; a downloaded file names its repository, `>central=`). Released
# UnBBayes jars that came from Maven Central stay cached, so nothing is downloaded again.
#
# Usage: drop-own-jars.sh [repository]   (default ~/.m2/repository)
# Hosted runners only when run by Actions: a self-hosted runner's ~/.m2 is a person's own, and is left alone.
set -euo pipefail
repo="${1:-$HOME/.m2/repository}"
own="$repo/org/unbbayes"
if [ "${GITHUB_ACTIONS:-}" = true ] && [ "${RUNNER_ENVIRONMENT:-}" != github-hosted ]; then
  echo "Not a hosted runner: its Maven repository is left alone"
  exit 0
fi
if [ ! -d "$own" ]; then
  echo "Removed 0 own UnBBayes artifact version(s)"
  exit 0
fi
n=0
for dir in "$own"/*/*/; do
  [ -d "$dir" ] || continue
  dir="${dir%/}"
  if [[ "$dir" == *-SNAPSHOT ]] || grep -qs '>=' "$dir/_remote.repositories"; then
    rm -rf "$dir"
    n=$((n + 1))
  fi
done
# the index of locally installed versions, which would still name the ones dropped
find "$own" -name maven-metadata-local.xml -type f -delete
echo "Removed $n own UnBBayes artifact version(s)"
