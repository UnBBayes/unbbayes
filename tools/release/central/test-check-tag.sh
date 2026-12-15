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
# MCP: its own pom (mcp/pom.xml) and its own branch release/mcp-<version> (#1673)
mcp_pom() { mkdir -p mcp; printf '<project xmlns="http://maven.apache.org/POM/4.0.0"><groupId>org.unbbayes</groupId><artifactId>unbbayes-mcp</artifactId><version>%s</version></project>\n' "$1" > mcp/pom.xml; }
git checkout -q -b release/mcp-1.1.0 "$snap"
mcp_pom 1.1.0
git add mcp/pom.xml; git commit -q -m "mcp release commit"
mcprel=$(git rev-parse HEAD)
git commit -q --allow-empty -m "a later commit on the MCP release branch"
mcptip=$(git rev-parse HEAD)
git checkout -q main
git checkout -q -b release/mcp-1.2.0 "$snap"
mcp_pom 1.2.0-SNAPSHOT
git add mcp/pom.xml; git commit -q -m "mcp snapshot"
mcpsnap=$(git rev-parse HEAD)
git checkout -q main
git checkout -q -b release/mcp-1.3.0 "$snap"
mcp_pom 1.9.9
git add mcp/pom.xml; git commit -q -m "mcp other version"
mcpother=$(git rev-parse HEAD)
git checkout -q main
# remote-tracking refs, as the workflow's fetch makes them
git update-ref refs/remotes/origin/release/mcp-1.1.0 "$mcptip"
git update-ref refs/remotes/origin/release/mcp-1.2.0 "$mcpsnap"
git update-ref refs/remotes/origin/release/mcp-1.3.0 "$mcpother"
git update-ref refs/remotes/origin/main "$snap"
git update-ref refs/remotes/origin/release/4.49.0 "$rel"
git update-ref refs/remotes/origin/release/4.50.0 "$snaptip"

fails=0
expect() { # expected exit code, tag, sha, label; the kind follows the tag, as each workflow's own does
  local want=$1 tag=$2 sha=$3 label=$4 got=0 kind=core
  case "$tag" in mcp-*) kind=mcp ;; learning-*) kind=learning ;; esac
  "$here/check-tag.sh" "$kind" "$tag" "$sha" >/dev/null 2>&1 || got=$?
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
expect 1 mcp-v1.0.0 "$rel" "MCP tag with no release/mcp-1.0.0 branch"
expect 0 mcp-v1.1.0 "$mcptip" "MCP tag on the tip of release/mcp-1.1.0, mcp/pom.xml 1.1.0"
expect 1 mcp-v1.1.0 "$mcprel"  "MCP tag on a release/mcp-1.1.0 commit that is not the tip"
expect 1 mcp-v1.2.0 "$mcpsnap" "MCP tag whose mcp/pom.xml is -SNAPSHOT"
expect 1 mcp-v1.3.0 "$mcpother" "MCP tag whose mcp/pom.xml says another version"
expect 1 mcp-v1.1.0 "$rel"     "MCP tag on a core release commit (no mcp/pom.xml)"
expect 1 v1.1.0 "$mcptip"      "core tag on the MCP release tip (the core pom says 4.49.0-SNAPSHOT)"
expect 1 mcp-v1.1.0-rc1 "$mcptip" "MCP release candidate tag"
expect 1 mcp-1.1.0 "$mcptip"   "MCP tag without the v"
# the kind is explicit: each workflow takes only its own tags, whatever the commit looks like
expect_kind() { # expected exit code, kind, tag, sha, label
  local want=$1 kind=$2 tag=$3 sha=$4 label=$5 got=0
  "$here/check-tag.sh" "$kind" "$tag" "$sha" >/dev/null 2>&1 || got=$?
  if [ "$got" -eq "$want" ]; then echo "ok   $label"; else echo "FAIL $label (exit $got, wanted $want)"; fails=1; fi
}
expect_kind 0 core v4.49.0 "$rel"          "core workflow, core tag"
expect_kind 0 mcp mcp-v1.1.0 "$mcptip"    "mcp workflow, mcp tag"
expect_kind 1 core mcp-v1.1.0 "$mcptip"   "core workflow refuses an mcp tag even on a good mcp release tip"
expect_kind 1 mcp v4.49.0 "$rel"          "mcp workflow refuses a core tag even on a good core release commit"
expect_kind 1 other v4.49.0 "$rel"        "an unknown kind is refused"
expect_kind 1 "" v4.49.0 "$rel"           "an empty kind is refused"
# a tagged commit that satisfies both rules still goes only to the workflow of its own kind
git checkout -q -b release/9.9.9 "$mcptip"; pom 9.9.9; git commit -q -am "core pom on a branch with mcp/pom.xml"
both=$(git rev-parse HEAD); git checkout -q main
git update-ref refs/remotes/origin/release/9.9.9 "$both"
git checkout -q -b release/mcp-9.9.9 "$both"; mcp_pom 9.9.9; git commit -q -am "mcp pom 9.9.9"
bothmcp=$(git rev-parse HEAD); git checkout -q main
git update-ref refs/remotes/origin/release/mcp-9.9.9 "$bothmcp"
expect_kind 1 core mcp-v9.9.9 "$bothmcp"  "core workflow refuses mcp-v9.9.9 though core's pom also says 9.9.9"
expect_kind 1 mcp v9.9.9 "$both"          "mcp workflow refuses v9.9.9 though mcp/pom.xml also says 9.9.9"
# Learning (#1482): modules/unbbayes.learning/pom.xml and its own branch release/learning-<version>
learning_pom() { mkdir -p modules/unbbayes.learning; printf '<project xmlns="http://maven.apache.org/POM/4.0.0"><parent><groupId>g</groupId><artifactId>p</artifactId><version>9.9.9</version></parent><groupId>org.unbbayes</groupId><artifactId>unbbayes.learning</artifactId><version>%s</version></project>\n' "$1" > modules/unbbayes.learning/pom.xml; }
git checkout -q -b learning-main "$snap"
learning_pom 1.15.0-SNAPSHOT
git add modules; git commit -q -m "learning on main, snapshot"
lsnap=$(git rev-parse HEAD)
git checkout -q -b release/learning-1.15.0
learning_pom 1.15.0
git commit -q -am "learning release commit"
lrel=$(git rev-parse HEAD)
git checkout -q main
git checkout -q -b release/learning-1.16.0 "$lsnap"
learning_pom 1.15.9
git commit -q -am "learning other version"
lother=$(git rev-parse HEAD)
git checkout -q main
git update-ref refs/remotes/origin/release/learning-1.15.0 "$lrel"
git update-ref refs/remotes/origin/release/learning-1.16.0 "$lother"
git update-ref refs/remotes/origin/release/learning-1.17.0 "$lsnap"
expect 0 learning-v1.15.0 "$lrel"   "Learning tag on the tip of release/learning-1.15.0, its pom 1.15.0"
expect 1 learning-v1.15.0 "$lsnap"  "Learning tag on main, whose Learning pom is -SNAPSHOT (not the branch tip either)"
expect 1 learning-v1.17.0 "$lsnap"  "Learning tag on the tip of release/learning-1.17.0 whose pom is -SNAPSHOT"
expect 1 learning-v1.16.0 "$lother" "Learning tag whose pom says another version"
expect 1 learning-v1.14.11 "$lrel"  "Learning tag with no release/learning-1.14.11 branch"
expect 1 learning-v1.15.0-rc1 "$lrel" "Learning release candidate tag"
expect 1 learning-1.15.0 "$lrel"    "Learning tag without the v"
expect 1 learning-v1.15.0 "$rel"    "Learning tag on a core release commit (no Learning pom)"
expect_kind 1 core learning-v1.15.0 "$lrel"  "core workflow refuses a Learning tag"
expect_kind 1 mcp learning-v1.15.0 "$lrel"   "mcp workflow refuses a Learning tag"
expect_kind 1 learning v4.49.0 "$rel"        "Learning workflow refuses a core tag"
expect_kind 1 learning mcp-v1.1.0 "$mcptip"  "Learning workflow refuses an mcp tag"
# the same version on the Learning release commit: refused for the prefix alone, not for a version mismatch
expect_kind 1 learning v1.15.0 "$lrel"     "Learning workflow refuses v1.15.0 on its own release commit"
expect_kind 1 learning mcp-v1.15.0 "$lrel" "Learning workflow refuses mcp-v1.15.0 on its own release commit"
exit $fails
