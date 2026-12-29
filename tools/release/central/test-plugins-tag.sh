#!/usr/bin/env bash
# Tests of plugins-tag.sh (#2062): only a plugins-v* tag run answers yes. Run from anywhere; needs only bash.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
fails=0
expect() { # expected exit code, label, env...
  local want=$1 label=$2 got
  shift 2
  set +e; env -u GITHUB_REF_TYPE -u GITHUB_REF -u GITHUB_REF_NAME "$@" "$here/plugins-tag.sh"; got=$?; set -e
  if [ "$got" = "$want" ]; then echo "ok   $label"; else echo "FAIL $label (exit $got, wanted $want)"; fails=1; fi
}
expect 0 "a plugins tag (GITHUB_REF)" GITHUB_REF=refs/tags/plugins-v4.50.0-p3
expect 0 "a plugins tag (GITHUB_REF_TYPE and GITHUB_REF_NAME only)" GITHUB_REF_TYPE=tag GITHUB_REF_NAME=plugins-v4.50.0-p3
expect 0 "a plugins tag (both)" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/plugins-v4.50.0-p3 GITHUB_REF_NAME=plugins-v4.50.0-p3
expect 1 "outside CI" 
expect 1 "a push to main" GITHUB_REF_TYPE=branch GITHUB_REF=refs/heads/main GITHUB_REF_NAME=main
expect 1 "a pull request" GITHUB_REF=refs/pull/2800/merge
expect 1 "a core tag" GITHUB_REF=refs/tags/v4.50.0
expect 1 "a Learning tag" GITHUB_REF_TYPE=tag GITHUB_REF=refs/tags/learning-v1.16.0
expect 1 "a web tag (GITHUB_REF_NAME only)" GITHUB_REF_TYPE=tag GITHUB_REF_NAME=web-v1.1.0
expect 1 "a branch named plugins-v4.50.0-p3 is not a tag" GITHUB_REF_TYPE=branch GITHUB_REF=refs/heads/plugins-v4.50.0-p3 GITHUB_REF_NAME=plugins-v4.50.0-p3
# --pin (#1438): a SNAPSHOT pin skips the plug-in, but never on a plug-ins tag
expect_pin() { # expected exit code, expected text, label, version, env...
  local want=$1 text=$2 label=$3 v=$4 got out
  shift 4
  set +e; out=$(env -u GITHUB_REF_TYPE -u GITHUB_REF -u GITHUB_REF_NAME "$@" "$here/plugins-tag.sh" --pin unbbayes.metaphor "$v" 2>&1); got=$?; set -e
  if [ "$got" = "$want" ] && grep -qF -- "$text" <<<"$out"; then echo "ok   $label"
  else echo "FAIL $label (exit $got, wanted $want; output: $out)"; fails=1; fi
}
expect_pin 0 "" "--pin: a released core, on a branch" 4.52.0 GITHUB_REF=refs/heads/main
expect_pin 0 "" "--pin: a released core, on a plug-ins tag" 5.0.0 GITHUB_REF=refs/tags/plugins-v5.0.0
expect_pin 0 "" "--pin: a release candidate counts as released" 5.0.0-rc1 GITHUB_REF=refs/heads/main
expect_pin 3 "::warning::unbbayes.metaphor dry run skipped: it pins core 5.0.0-SNAPSHOT" "--pin: a SNAPSHOT on a pull request: skip" 5.0.0-SNAPSHOT GITHUB_REF=refs/pull/4243/merge
expect_pin 3 "::warning::" "--pin: a SNAPSHOT on a Learning tag: skip" 5.0.0-SNAPSHOT GITHUB_REF=refs/tags/learning-v1.18.1
expect_pin 1 "::error::unbbayes.metaphor pins unbbayes.core.release 5.0.0-SNAPSHOT" "--pin: a SNAPSHOT on a plug-ins tag: fail" 5.0.0-SNAPSHOT GITHUB_REF=refs/tags/plugins-v5.0.0
expect_pin 1 "::error::" "--pin: no version: fail" "" GITHUB_REF=refs/heads/main
exit $fails
