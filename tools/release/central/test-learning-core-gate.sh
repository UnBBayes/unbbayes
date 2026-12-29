#!/usr/bin/env bash
# Tests of learning-core-gate.sh on small jars (#1088; only Learning tags fail, #2647). Run from anywhere; needs only python3.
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
  set +e; out=$(env -u GITHUB_REF_TYPE -u GITHUB_REF -u GITHUB_REF_NAME "$@" "$here/learning-core-gate.sh" "$j" 2>&1); got=$?; set -e
  if [ "$got" = "$want" ] && { [ -z "$text" ] || grep -qF -- "$text" <<<"$out"; }; then echo "ok   $label"
  else echo "FAIL $label (exit $got, wanted $want; output: $out)"; fails=1; fi
}
expect 0 "has unbbayes.actions.DataLearner" "a core with DataLearner builds, on a branch" "$work/with.jar" GITHUB_REF=refs/heads/main
expect 0 "" "a core with DataLearner builds, on a tag" "$work/with.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
expect 3 "::warning::Learning release blocked on a Core release with DataLearner (4.50.0)" "no DataLearner on a push or PR: skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=branch GITHUB_REF=refs/pull/2196/merge
expect 3 "::warning::" "no DataLearner, run outside CI: skip with a warning" "$work/without.jar"
expect 1 "::error::" "no DataLearner on a Learning tag run: fail" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
expect 1 "::error::" "no DataLearner on a Learning tag run (GITHUB_REF only): fail" "$work/without.jar" GITHUB_REF=refs/tags/learning-v1.17.0
expect 1 "::error::" "no DataLearner on a Learning tag run (GITHUB_REF_TYPE and GITHUB_REF_NAME only): fail" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF_NAME=learning-v1.16.0
# #2647: a tag that does not ship Learning skips with the warning, as a push does (web-v1.1.0 and
# research/h5-run-freeze went red on it); a core v* tag publishes no Learning bundle either
expect 3 "::warning::" "no DataLearner on a web tag: skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/web-v1.1.0
expect 3 "::warning::" "no DataLearner on a research tag: skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/research/h5-run-freeze
expect 3 "::warning::" "no DataLearner on a core tag: skip with a warning" "$work/without.jar" GITHUB_REF=refs/tags/v4.50.0
expect 3 "::warning::" "no DataLearner on a python tag (GITHUB_REF_NAME only): skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=tag GITHUB_REF_NAME=python-v1.0.0
expect 3 "::warning::" "a branch named learning-v1.16.0 is not a tag: skip with a warning" "$work/without.jar" GITHUB_REF_TYPE=branch GITHUB_REF=refs/heads/learning-v1.16.0 GITHUB_REF_NAME=learning-v1.16.0
expect 1 "::error::" "an unreadable jar fails" "$work/bad.jar"
expect 1 "::error::" "a missing jar fails" "$work/missing.jar"
# --learning-tag (dry-run-learning.sh asks it before failing on a core it cannot resolve, #2647)
tag() { # expected exit code, label, env...
  local want=$1 label=$2 got
  shift 2
  set +e; env -u GITHUB_REF_TYPE -u GITHUB_REF -u GITHUB_REF_NAME "$@" "$here/learning-core-gate.sh" --learning-tag >/dev/null 2>&1; got=$?; set -e
  if [ "$got" = "$want" ]; then echo "ok   $label"; else echo "FAIL $label (exit $got, wanted $want)"; fails=1; fi
}
tag 0 "--learning-tag: a learning-v tag is a Learning tag" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
tag 0 "--learning-tag: GITHUB_REF_NAME alone on a tag run" GITHUB_REF_TYPE=tag GITHUB_REF_NAME=learning-v1.16.0
tag 1 "--learning-tag: a web tag is not" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/web-v1.1.0
tag 1 "--learning-tag: a core tag is not" GITHUB_REF=refs/tags/v4.50.0
tag 1 "--learning-tag: a branch is not" GITHUB_REF_TYPE=branch GITHUB_REF=refs/heads/main GITHUB_REF_NAME=main
tag 1 "--learning-tag: outside CI is not"
# --pin (#1438): a SNAPSHOT pin skips, but never on a Learning tag
expect_pin() { # expected exit code, expected text, label, version, env...
  local want=$1 text=$2 label=$3 v=$4 got out
  shift 4
  set +e; out=$(env -u GITHUB_REF_TYPE -u GITHUB_REF -u GITHUB_REF_NAME "$@" "$here/learning-core-gate.sh" --pin "$v" 2>&1); got=$?; set -e
  if [ "$got" = "$want" ] && grep -qF -- "$text" <<<"$out"; then echo "ok   $label"
  else echo "FAIL $label (exit $got, wanted $want; output: $out)"; fails=1; fi
}
expect_pin 0 "" "--pin: a released core, on a branch" 4.50.0 GITHUB_REF=refs/heads/main
expect_pin 0 "" "--pin: a released core, on a Learning tag" 5.0.0 GITHUB_REF=refs/tags/learning-v1.18.1
expect_pin 0 "" "--pin: a release candidate counts as released" 5.0.0-rc1 GITHUB_REF=refs/heads/main
expect_pin 3 "::warning::Learning dry run skipped: it pins core 5.0.0-SNAPSHOT" "--pin: a SNAPSHOT on a pull request: skip" 5.0.0-SNAPSHOT GITHUB_REF=refs/pull/4243/merge
expect_pin 3 "::warning::" "--pin: a SNAPSHOT on a core tag: skip" 5.0.0-SNAPSHOT GITHUB_REF=refs/tags/v5.0.0-rc1
expect_pin 1 "::error::unbbayes.core.release is 5.0.0-SNAPSHOT" "--pin: a SNAPSHOT on a Learning tag: fail" 5.0.0-SNAPSHOT GITHUB_REF=refs/tags/learning-v1.18.1
expect_pin 1 "::error::" "--pin: no version: fail" "" GITHUB_REF=refs/heads/main
exit $fails
