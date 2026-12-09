#!/usr/bin/env bash
# Checks tools/ci/mvn (issue #1242) against a fake `mvn`, with no network. Exits 0 if it
#   - runs a good build once and passes its stdout through untouched (for -DforceStdout),
#   - retries a download failure (HTTP 429, printed on stdout or on stderr) and succeeds when the
#     retry does,
#   - never retries a build or test failure,
#   - gives up after the allowed retries when the download keeps failing.
# Run by unbbayes.tools.MvnShimTest; also runnable by hand.
set -u
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
T="$(mktemp -d)"
mkdir -p "$T/real"
cat > "$T/real/mvn" <<'FAKE'
#!/usr/bin/env bash
n=$(cat "$FAKE_COUNT" 2>/dev/null || echo 0); n=$((n+1)); echo $n > "$FAKE_COUNT"
case "$FAKE_MODE" in
  # Maven prints its errors on stdout, so the 429 goes there, followed by lines after it
  flaky) if [ $n -lt 2 ]; then echo "[ERROR] Failed to execute goal: status code: 429, reason phrase: Too Many Requests"; echo "[ERROR] -> [Help 1]"; exit 1; fi; echo "VALUE-1.2.3"; exit 0;;
  flaky-stderr) if [ $n -lt 2 ]; then echo "Could not transfer artifact x: status code: 429" >&2; exit 1; fi; echo "VALUE-1.2.3"; exit 0;;
  testfail) echo "[ERROR] Tests run: 3, Failures: 1" >&2; exit 1;;
  always429) echo "Could not transfer artifact x: status code: 429"; exit 1;;
  ok) echo "VALUE-1.2.3"; exit 0;;
esac
FAKE
chmod +x "$T/real/mvn"

fail=0
# usage: check <mode> <expected exit> <expected calls> <expected last stdout line>
# The shim passes the build's own output through, so earlier lines (the 429 text of a failed
# attempt) are there too; a successful run ends with the value, a failed one with no value.
check() {
  local mode=$1 want_rc=$2 want_calls=$3 want_out=$4
  local out rc calls
  out=$(FAKE_MODE=$mode FAKE_COUNT="$T/count-$mode" PATH="$HERE:$T/real:$PATH" \
        MVN_SHIM_RETRIES=2 MVN_SHIM_DELAY=1 mvn -q x 2>/dev/null)
  rc=$?
  out=$(printf '%s\n' "$out" | grep -E '^VALUE-' | tail -n 1)
  calls=$(cat "$T/count-$mode")
  if [ "$rc" != "$want_rc" ] || [ "$calls" != "$want_calls" ] || [ "$out" != "$want_out" ]; then
    echo "FAIL $mode: exit $rc (want $want_rc), calls $calls (want $want_calls), stdout [$out] (want [$want_out])"
    fail=1
  else
    echo "ok   $mode"
  fi
}
check ok        0 1 "VALUE-1.2.3"
check flaky     0 2 "VALUE-1.2.3"
check flaky-stderr 0 2 "VALUE-1.2.3"
check testfail  1 1 ""
check always429 1 3 ""
exit $fail
