#!/usr/bin/env bash
# Runs the program of every API tutorial (docs/tutorials/*-api.md) on the plug-in as users install it, and
# checks that it prints exactly the output the page shows (issue #443, release bar #408 step 3b).
#
# Usage, from the repository root, after tools/plugin-check/check-plugins.sh (which builds the download and
# the ZIPs and installs each ZIP into target/plugin-check/check/<zip>/):
#   tools/plugin-check/run-api-tutorials.sh               # every API tutorial
#   tools/plugin-check/run-api-tutorials.sh learning-api  # only the pages whose name contains this text
#
# A page names its plug-in, its main class and the program's arguments in a marker:
#   <!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData args=modules/unbbayes.learning/examples/x.txt -->
# and shows the program and its output in two fenced blocks:
#   ```java title="LearnFromData.java"      (the whole program, in the default package)
#   ```text title="Output"                  (exactly what it prints on standard output)
# The program is compiled and run against that plug-in's installed download, with the download's jar, its
# lib/ folder and every plug-in jar in its plugins/ folder on the class path, the way the page tells readers
# to run it. Arguments are paths from the repository root, where the program runs.
# A page that uses several plug-ins names them all, separated by commas (no spaces), e.g.
#   plugin=unbbayes.simulation.sampling.GibbsSampling,unbbayes.simulation.likelihoodweighting.inference
# The program then runs on the first one's installed download, with the plug-in jars of the others' installed
# downloads added to the class path: the same as unzipping every ZIP into one plugins/ folder (#416).
# A page that needs no plug-in (a core feature, such as influence diagrams, #413) says plugin=core: the program
# then runs on the core download alone, unpacked by check-plugins.sh into target/plugin-check/base/.
# Prints OK or FAIL (with a diff) per page; exits 1 if any page fails.
set -eo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CHECK="$ROOT/target/plugin-check/check"
WORK="$ROOT/target/api-tutorials"
cd "$ROOT"
[ -d "$CHECK" ] || { echo "No $CHECK; run tools/plugin-check/check-plugins.sh first"; exit 2; }
rm -rf "$WORK"; mkdir -p "$WORK"

FENCE='```'
ok=0; failed=0
for page in docs/tutorials/*-api.md; do
	[ -f "$page" ] || continue
	case "$page" in *"${1:-}"*) ;; *) continue ;; esac
	name="$(basename "$page" .md)"
	marker="$(grep -oE '<!--[[:space:]]*api-tutorial:[^>]*-->' "$page" | head -1)"
	plugin="$(echo "$marker" | sed -nE 's/.*plugin=([^[:space:]]+).*/\1/p')"
	main="$(echo "$marker" | sed -nE 's/.*main=([A-Za-z0-9_]+).*/\1/p')"
	args="$(echo "$marker" | sed -nE 's/.*args=(.*[^[:space:]])[[:space:]]*-->.*/\1/p')"
	if [ -z "$plugin" ] || [ -z "$main" ]; then
		echo "FAIL $page: no <!-- api-tutorial: plugin=... main=... --> marker"; failed=$((failed + 1)); continue
	fi
	# the installed download of each plug-in's ZIP: <plugin>-<version>-dist; the first one is the base
	home=""; homes=""
	if [ "$plugin" = core ]; then
		home="$(ls -d "$ROOT/target/plugin-check/base"/*/ 2>/dev/null | head -1)"; home="${home%/}"; homes="$home"
	fi
	for p in $([ "$plugin" = core ] || echo "${plugin//,/ }"); do
		h="$(ls -d "$CHECK/$p"-[0-9]*-dist 2>/dev/null | head -1)"
		if [ -z "$h" ]; then home=""; break; fi
		[ -z "$home" ] && home="$h"
		homes="$homes $h"
	done
	if [ -z "$home" ]; then
		echo "FAIL $page: no installed download for $plugin in $CHECK"; failed=$((failed + 1)); continue
	fi
	dir="$WORK/$name"; mkdir -p "$dir/src" "$dir/classes"
	# the program: the lines between ```java title="<Main>.java" and the next ```
	awk -v open="^${FENCE}java title=\"$main.java\"" '$0 ~ open { on = 1; next } on && /^```/ { exit } on { print }' \
		"$page" > "$dir/src/$main.java"
	awk '/^```text title="Output"/ { on = 1; next } on && /^```/ { exit } on { print }' "$page" > "$dir/expected.txt"
	if [ ! -s "$dir/src/$main.java" ] || [ ! -s "$dir/expected.txt" ]; then
		echo "FAIL $page: needs a ${FENCE}java title=\"$main.java\" block and a ${FENCE}text title=\"Output\" block"
		failed=$((failed + 1)); continue
	fi
	# shellcheck disable=SC2086 # homes are paths without spaces
	cp="$(ls "$home"/unbbayes-*.jar | head -1):$home/lib/*:$(for h in $homes; do find "$h/plugins" -name '*.jar'; done \
		| sort -u | tr '\n' ':')"
	if ! javac -nowarn -encoding UTF-8 -d "$dir/classes" -cp "$cp" "$dir/src/$main.java" 2> "$dir/javac.err"; then
		echo "FAIL $page: does not compile"; sed 's/^/   /' "$dir/javac.err" | head -20; failed=$((failed + 1)); continue
	fi
	# shellcheck disable=SC2086 # args are space-separated paths without spaces
	if ! java -Djava.awt.headless=true -Dlog4j.configuration=file:/dev/null -cp "$dir/classes:$cp" "$main" $args \
		> "$dir/actual.txt" 2> "$dir/java.err"; then
		echo "FAIL $page: the program failed"; tail -20 "$dir/java.err" | sed 's/^/   /'; failed=$((failed + 1)); continue
	fi
	if diff -u "$dir/expected.txt" "$dir/actual.txt" > "$dir/diff.txt"; then
		echo "OK   $page ($plugin)"; ok=$((ok + 1))
	else
		echo "FAIL $page: the output differs from the page (- page, + program)"; sed 's/^/   /' "$dir/diff.txt"
		failed=$((failed + 1))
	fi
done
echo "ok=$ok failed=$failed"
[ $failed -eq 0 ]
