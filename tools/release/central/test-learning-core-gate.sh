#!/usr/bin/env bash
# Tests of learning-core-gate.sh on small jars (#1088). Run from anywhere; needs only python3.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fails=0
jar() { python3 -I -c 'import sys, zipfile
z = zipfile.ZipFile(sys.argv[1], "w")
for n in sys.argv[2:]: z.writestr(n, b"x")' "$@"; }
jar "$work/with.jar" META-INF/MANIFEST.MF unbbayes/actions/DataLearner.class unbbayes/actions/DataTable.class
jar "$work/without.jar" META-INF/MANIFEST.MF unbbayes/actions/ActionRegistry.class
echo 'not a jar' > "$work/bad.jar"
expect() { # expected exit code, expected text in the output ("" = any), label, jar, env...
  local want=$1 text=$2 label=$3 j=$4 got out
  shift 4
  set +e; out=$(env -u GITHUB_REF_TYPE -u GITHUB_REF "$@" "$here/learning-core-gate.sh" "$j" 2>&1); got=$?; set -e
  if [ "$got" = "$want" ] && { [ -z "$text" ] || grep -qF -- "$text" <<<"$out"; }; then echo "ok   $label"
  else echo "FAIL $label (exit $got, wanted $want; output: $out)"; fails=1; fi
}
expect 0 "has unbbayes.actions.DataLearner" "a core with DataLearner builds, on a branch" "$work/with.jar" GITHUB_REF=refs/heads/main
expect 0 "" "a core with DataLearner builds, on a tag" "$work/with.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
expect 3 "::warning::Learning release blocked on a Core release with DataLearner (4.50.0)" "no DataLearner on a push or PR: skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=branch GITHUB_REF=refs/pull/2196/merge
expect 3 "::warning::" "no DataLearner, run outside CI: skip with a warning" "$work/without.jar"
expect 1 "::error::" "no DataLearner on a tag run (GITHUB_REF_TYPE): fail" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
expect 1 "::error::" "no DataLearner on a tag run (GITHUB_REF only): fail" "$work/without.jar" GITHUB_REF=refs/tags/v4.50.0
expect 1 "::error::" "an unreadable jar fails" "$work/bad.jar"
expect 1 "::error::" "a missing jar fails" "$work/missing.jar"
exit $fails
