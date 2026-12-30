#!/usr/bin/env bash
# Tests tools/plugin-check/run-tutorial-checks.sh (#1624) with stand-in commands: both halves run at the
# same time, a failure in either one fails the script and is named, and both logs are printed.
# Run: tools/plugin-check/test-run-tutorial-checks.sh
set -u
SCRIPT="$(cd "$(dirname "$0")" && pwd)/run-tutorial-checks.sh"
failures=0
STUBS="$(mktemp -d)"; trap 'rm -rf "$STUBS"' EXIT
printf 'echo "half failed"\nexit 3\n' > "$STUBS/exit3.sh"

# check <name> <expected exit> <expected text...>: runs the script with the PAGE/API commands set by the caller
check() {
	local name="$1" want="$2"; shift 2
	local out status
	out="$("$SCRIPT" 2>&1)"; status=$?
	if [ "$status" -ne "$want" ]; then
		echo "FAIL $name: exit $status, expected $want"; echo "$out" | sed 's/^/   /'; failures=$((failures + 1)); return
	fi
	for text in "$@"; do
		if ! grep -qF -- "$text" <<< "$out"; then
			echo "FAIL $name: no \"$text\" in the output"; echo "$out" | sed 's/^/   /'; failures=$((failures + 1)); return
		fi
	done
	echo "ok   $name"
}

export PAGE_TESTS_CMD="echo Tests run: 6, Failures: 0" API_TUTORIALS_CMD="echo ok=27 failed=0"
check "both pass" 0 "Tests run: 6" "ok=27 failed=0" "(exit 0)"

export PAGE_TESTS_CMD="false"
check "a failing page test fails the step" 1 "FAILED: the tutorial page tests" "ok=27 failed=0"

export PAGE_TESTS_CMD="echo Tests run: 6" API_TUTORIALS_CMD="bash $STUBS/exit3.sh"
check "a failing API tutorial fails the step" 1 "FAILED: the API tutorials" "(exit 3)"

# In parallel: two 2-second halves take about 2 s, not 4.
export PAGE_TESTS_CMD="sleep 2" API_TUTORIALS_CMD="sleep 2"
start=$SECONDS
check "both halves run at the same time" 0 "(exit 0)"
if [ $((SECONDS - start)) -ge 4 ]; then echo "FAIL the halves ran one after the other ($((SECONDS - start)) s)"; failures=$((failures + 1)); fi

# The Maven pattern reaches the command unglobbed, even with a matching file in the folder.
mkdir -p "$(dirname "$SCRIPT")/../../target"
touch "$(dirname "$SCRIPT")/../../-Dtest=XPageTest"
export PAGE_TESTS_CMD="echo arg -Dtest=*PageTest" API_TUTORIALS_CMD="true"
check "the -Dtest pattern is not globbed" 0 "arg -Dtest=*PageTest"
rm -f "$(dirname "$SCRIPT")/../../-Dtest=XPageTest"

# The real command takes the tutorial page tests only, not every class named *PageTest (#4747).
if grep -q -- '-Dtest=unbbayes\.docs\.\*PageTest ' "$SCRIPT"; then echo "ok   only the page tests of unbbayes.docs"
else echo "FAIL the page tests are not limited to unbbayes.docs"; failures=$((failures + 1)); fi

[ "$failures" -eq 0 ] && echo "all passed" || { echo "$failures failed"; exit 1; }
