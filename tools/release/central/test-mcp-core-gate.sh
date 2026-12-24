#!/usr/bin/env bash
# Tests of mcp-core-gate.sh on small Maven logs (#1008). Run from anywhere; needs nothing else.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fails=0
printf '[ERROR] COMPILATION ERROR : \n[ERROR] ServerConfig.java:[35,57] cannot find symbol\n' > "$work/compile.log"
printf '[ERROR] Could not find artifact org.unbbayes:unbbayes:jar:4.49.0 in central\n' > "$work/resolve.log"
expect() { # expected exit code, expected text, label, log, pinned core, dry-run core
  local got out
  set +e; out=$("$here/mcp-core-gate.sh" "$4" "$5" "$6" 2>&1); got=$?; set -e
  if [ "$got" = "$1" ] && grep -qF -- "$2" <<<"$out"; then echo "ok   $3"
  else echo "FAIL $3 (exit $got, wanted $1; output: $out)"; fails=1; fi
}
expect 3 "::warning::" "main needs a core that isn't released: skip with a warning" "$work/compile.log" 4.53.0-SNAPSHOT 4.49.0
expect 3 "::warning::" "a release on a newer core than the dry run's: skip with a warning" "$work/compile.log" 4.53.0 4.49.0
expect 1 "::error::" "doesn't compile on the core it names: fail" "$work/compile.log" 4.49.0 4.49.0
expect 1 "::error::" "any other failure: fail" "$work/resolve.log" 4.53.0-SNAPSHOT 4.49.0
expect 1 "::error::" "no log: fail" "$work/missing.log" 4.53.0-SNAPSHOT 4.49.0
exit $fails
