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
exit $fails
