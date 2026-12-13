#!/usr/bin/env bash
# Tests of check-tag.sh on a throwaway repository (#1510, #1634). Run from anywhere; needs git and python3.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
git init -q -b main .
git config user.email t@example.invalid; git config user.name test

# A minimal pom whose <version> is $1; the parent block carries a different version on purpose, to
# prove that only the project's own version counts.
pom() {
  cat > pom.xml <<POM
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <parent><groupId>g</groupId><artifactId>p</artifactId><version>9.9.9</version></parent>
  <groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>$1</version>
</project>
POM
}

pom 4.49.0-SNAPSHOT
git add pom.xml; git commit -q -m "main, snapshot"
snap=$(git rev-parse HEAD)
git checkout -q -b release/4.49.0
pom 4.49.0
git commit -q -am "release commit (not on main)"
rel=$(git rev-parse HEAD)
git commit -q --allow-empty -m "a later commit on the release branch"
tip=$(git rev-parse HEAD)
git checkout -q main
git checkout -q -b feature/unreviewed
pom 4.48.85
git commit -q -am "unreviewed, other version"
other=$(git rev-parse HEAD)
git checkout -q main
# a release branch whose tip still says -SNAPSHOT
git checkout -q -b release/4.50.0 "$snap"
snaptip=$snap
git checkout -q main
# remote-tracking refs, as the workflow's fetch makes them
git update-ref refs/remotes/origin/main "$snap"
git update-ref refs/remotes/origin/release/4.49.0 "$rel"
git update-ref refs/remotes/origin/release/4.50.0 "$snaptip"

fails=0
expect() { # expected exit code, tag, sha, label
  local want=$1 tag=$2 sha=$3 label=$4 got=0
  "$here/check-tag.sh" "$tag" "$sha" >/dev/null 2>&1 || got=$?
  if [ "$got" -eq "$want" ]; then echo "ok   $label"; else echo "FAIL $label (exit $got, wanted $want)"; fails=1; fi
}
expect 0 v4.49.0 "$rel"   "final tag on the tip of release/4.49.0, pom 4.49.0"
expect 1 v4.49.0 "$snap"  "final tag on main, whose pom is -SNAPSHOT (the v4.49.0 miss)"
expect 1 v4.50.0 "$snap"  "tag on the tip of release/4.50.0 whose pom is -SNAPSHOT"
expect 1 v4.49.0 "$other" "tag on a commit whose pom says another version"
expect 1 v4.48.85 "$other" "tag whose pom matches but there is no release/4.48.85 branch"
expect 1 v4.49.0 "$tip"   "tag on a release/4.49.0 commit that is not the tip (the tip moved on)"
expect 1 v4.49.0-rc1 "$rel" "release candidate tag"
expect 1 v4.49 "$rel"     "two-part tag"
expect 1 4.49.0 "$rel"    "tag without the v"
expect 1 mcp-v1.0.0 "$rel" "MCP tag is not core's"
exit $fails
