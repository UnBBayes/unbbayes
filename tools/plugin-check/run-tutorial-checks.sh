#!/usr/bin/env bash
# Runs the plug-in tutorial checks of the Build's `plugins` job side by side (#1624):
#
#   1. the tutorial page tests: each module's unbbayes.docs.*PageTest checks the numbers of its GUI tutorial
#      page (#443), modules in parallel (-T 1C). Only that package: other tests are named *PageTest too (a
#      window's page), and run side by side on one display they take the keyboard from each other (#4747);
#   2. the API tutorials: tools/plugin-check/run-api-tutorials.sh runs each API tutorial's program on its
#      installed ZIP and compares the output with the page.
#
# Neither reads what the other writes: the page tests use the compiled modules, the API tutorials the ZIPs
# that check-plugins.sh installed in target/plugin-check. Run one after the other they took about 3.3 min
# each, and about 110 s of each is the same Protégé (HermiT) query, so in parallel the pair takes about as
# long as the slower one.
#
# Each half writes its own log (target/page-tests.log, target/api-tutorials.log); both are printed after
# both finish, so the job log stays readable. The script fails if EITHER half fails, and says which.
#
# Run after tools/plugin-check/check-plugins.sh:   tools/plugin-check/run-tutorial-checks.sh
# The tests replace the two commands with PAGE_TESTS_CMD and API_TUTORIALS_CMD (tools/plugin-check/test-run-tutorial-checks.sh).
set -o pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
mkdir -p target
PAGES_LOG="$ROOT/target/page-tests.log"
API_LOG="$ROOT/target/api-tutorials.log"

# xvfb-run -a picks a free display number, so both halves can each start their own X server.
PAGE_TESTS_CMD="${PAGE_TESTS_CMD:-xvfb-run -a mvn -B -T 1C -f modules/pom.xml surefire:test -Dtest=unbbayes.docs.*PageTest -Dsurefire.failIfNoSpecifiedTests=false}"
API_TUTORIALS_CMD="${API_TUTORIALS_CMD:-tools/plugin-check/run-api-tutorials.sh}"

# No globbing when the command strings are split (-Dtest=unbbayes.docs.*PageTest goes to Maven as written).
set -f
start=$SECONDS
# Word splitting of the command strings is intended: each is a command line.
# shellcheck disable=SC2086
$PAGE_TESTS_CMD > "$PAGES_LOG" 2>&1 &
pages_pid=$!
# shellcheck disable=SC2086
$API_TUTORIALS_CMD > "$API_LOG" 2>&1 &
api_pid=$!

# `wait <pid>` returns that child's exit status; collect both before deciding.
pages_status=0; wait "$pages_pid" || pages_status=$?
api_status=0; wait "$api_pid" || api_status=$?

echo "== Plug-in tutorial pages (exit $pages_status)"
# one "Tests run" line per page test, so the log shows which pages were checked
grep -E 'Tests run:|FAIL|ERROR|BUILD' "$PAGES_LOG" || cat "$PAGES_LOG"
echo "== API tutorials on the installed plug-ins (exit $api_status)"
cat "$API_LOG"
echo "== Both took $((SECONDS - start)) s side by side"

[ "$pages_status" -eq 0 ] || echo "FAILED: the tutorial page tests (see $PAGES_LOG)"
[ "$api_status" -eq 0 ] || echo "FAILED: the API tutorials (see $API_LOG)"
[ "$pages_status" -eq 0 ] && [ "$api_status" -eq 0 ]
