#!/usr/bin/env bash
# Tests of check-tag.sh on a throwaway repository (#1510). Run from anywhere; needs only git.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"
git init -q -b main .
git config user.email t@example.invalid; git config user.name test
git commit -q --allow-empty -m base
base=$(git rev-parse HEAD)
git checkout -q -b release/4.49.0
git commit -q --allow-empty -m "release commit (not on main)"
rel=$(git rev-parse HEAD)
git checkout -q main
git checkout -q -b feature/unreviewed
git commit -q --allow-empty -m "unreviewed"
other=$(git rev-parse HEAD)
git checkout -q main
# remote-tracking refs, as the workflow's fetch makes them
git update-ref refs/remotes/origin/main "$base"
git update-ref refs/remotes/origin/release/4.49.0 "$rel"

fails=0
expect() { # expected exit code, tag, sha, label
  local want=$1 tag=$2 sha=$3 label=$4 got=0
  "$here/check-tag.sh" "$tag" "$sha" >/dev/null 2>&1 || got=$?
  if [ "$got" -eq "$want" ]; then echo "ok   $label"; else echo "FAIL $label (exit $got, wanted $want)"; fails=1; fi
}
expect 0 v4.49.0 "$base"  "final tag on main"
expect 0 v4.49.0 "$rel"   "final tag on a release/* commit that is not on main"
expect 1 v4.49.0 "$other" "final tag on a commit of neither"
expect 1 v4.49.0-rc1 "$rel" "release candidate tag"
expect 1 v4.49 "$rel"     "two-part tag"
expect 1 4.49.0 "$rel"    "tag without the v"
expect 1 mcp-v1.0.0 "$rel" "MCP tag is not core's"
exit $fails
