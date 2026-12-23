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
# A page may show several programs (#691): one marker per program, each followed somewhere below by its
# ```java title="<Main>.java" block, and the first ```text title="Output" block after that is its output.
# Options a marker may give, before args= (#691):
#   jvm=<option>,<option>  Java options, separated by commas, e.g. jvm=--add-opens=java.base/java.net=ALL-UNNAMED
#   display=yes            the program needs a display (the Protégé plug-in's editor kit): it runs without
#                          java.awt.headless, under xvfb-run where there is no display (Linux CI)
#   dir=download           the program runs in the installed download's folder, as the page tells readers to,
#                          and args= are paths in that folder; a * in them matches the plug-in's version
#   skip=<reason>          last, instead of args=: the program is compiled but not run (for example, it needs
#                          a server, or a bug stops it); the script prints the reason, and the page says it too
# The program is compiled and run against that plug-in's installed download, with the download's jar, its
# lib/ folder, every plug-in jar in its plugins/ folder and every folder a plugin.xml declares as a resource
# library (the plug-in loader puts those on the class path too) on the class path, the way the page tells
# readers to run it. Arguments are paths from the repository root, where the program runs.
# A page that uses several plug-ins names them all, separated by commas (no spaces), e.g.
#   plugin=unbbayes.simulation.sampling.GibbsSampling,unbbayes.simulation.likelihoodweighting.inference
# The program then runs on the first one's installed download, with the plug-in jars of the others' installed
# downloads added to the class path: the same as unzipping every ZIP into one plugins/ folder (#416).
# A page about the core's own plug-ins (the readers and writers in the download's plugins/ folder, #412) or a
# core feature (influence diagrams, #413) says plugin=core: the program then runs on the plain download,
# without any ZIP.
# Prints OK, FAIL (with a diff) or SKIP per program; exits 1 if any program fails.
# The programs are compiled in one JVM (CompileAll.java) and those that need no Java options, display or exit are run
# in one JVM too (RunAll.java, #2688): both start in source-file mode, so they need a JDK 11+. On an older Java, or to
# run every program in its own JVM as before, set API_TUTORIAL_ONE_BY_ONE=1; API_TUTORIAL_SHARED_JVM=0 only turns the
# shared run off.
set -eo pipefail
# The core jar of an UnBBayes folder: unbbayes.jar in a release download (unbbayes-<version>.zip),
# unbbayes-<version>.jar in a build (#2332). With neither, it says so and fails (#2339); callers write
# jar="$(core_jar "$dir")" || exit 1 on a line of its own. A [ -f ] loop, not ls: under set -eo pipefail an ls of
# a name that is missing (one of the two always is) stops the script.
core_jar() {
	local j
	for j in "$1"/unbbayes.jar "$1"/unbbayes-*.jar; do
		if [ -f "$j" ]; then echo "$j"; return 0; fi
	done
	echo "no core jar in $1 (unbbayes.jar or unbbayes-<version>.jar)" >&2
	return 1
}

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CHECK="$ROOT/target/plugin-check/check"
WORK="$ROOT/target/api-tutorials"
cd "$ROOT"
[ -d "$CHECK" ] || { echo "No $CHECK; run tools/plugin-check/check-plugins.sh first"; exit 2; }
rm -rf "$WORK"; mkdir -p "$WORK"

FENCE='```'
ok=0; failed=0; skipped=0

# Runs one program of a page. $1 page, $2 its marker, $3 the folder for the program's files, $4 the part:
# "prepare" (the source, the class path; a failure is reported here), "finish" (run it and compare, after the
# programs of every page were compiled in one JVM, CompileAll.java), or "both" (compile it too: the one-by-one way).
run_program() {
	local page="$1" marker="$2" dir="$3" mode="${4:-both}" plugin main args jvm display rundir skip home homes p h cp start
	local headless=true wrap=""
	# prepare failed and said so: nothing to run
	if [ "$mode" = finish ] && [ ! -f "$dir/cp.txt" ]; then return; fi
	plugin="$(echo "$marker" | sed -nE 's/.*plugin=([^[:space:]]+).*/\1/p')"
	main="$(echo "$marker" | sed -nE 's/.*main=([A-Za-z0-9_]+).*/\1/p')"
	args="$(echo "$marker" | sed -nE 's/.*args=(.*[^[:space:]])[[:space:]]*-->.*/\1/p')"
	jvm="$(echo "$marker" | sed -nE 's/.* jvm=([^[:space:]]+).*/\1/p' | tr ',' ' ')"
	display="$(echo "$marker" | sed -nE 's/.* display=([^[:space:]]+).*/\1/p')"
	rundir="$(echo "$marker" | sed -nE 's/.* dir=([^[:space:]]+).*/\1/p')"
	skip="$(echo "$marker" | sed -nE 's/.* skip=(.*[^[:space:]])[[:space:]]*-->.*/\1/p')"
	if [ -z "$plugin" ] || [ -z "$main" ]; then
		echo "FAIL $page: no <!-- api-tutorial: plugin=... main=... --> marker"; failed=$((failed + 1)); return
	fi
	# the installed download of each plug-in's ZIP: <plugin>-<version>-dist; the first one is the base
	home=""; homes=""
	for p in ${plugin//,/ }; do
		if [ "$p" = core ]; then
			h="$(ls -d "$ROOT"/target/plugin-check/base/*/ 2>/dev/null | head -1)"; h="${h%/}"
		else
			h="$(ls -d "$CHECK/$p"-[0-9]*-dist 2>/dev/null | head -1)"
		fi
		if [ -z "$h" ]; then home=""; break; fi
		[ -z "$home" ] && home="$h"
		homes="$homes $h"
	done
	if [ -z "$home" ]; then
		echo "FAIL $page ($main): no installed download for $plugin in $CHECK"; failed=$((failed + 1)); return
	fi
	mkdir -p "$dir/src" "$dir/classes"
	# the program: the lines between ```java title="<Main>.java" and the next ```
	awk -v open="^${FENCE}java title=\"$main.java\"" '$0 ~ open { on = 1; next } on && /^```/ { exit } on { print }' \
		"$page" > "$dir/src/$main.java"
	# its output: the first ```text title="Output" block after the program
	start="$(grep -nE "^${FENCE}java title=\"$main.java\"" "$page" | head -1 | cut -d: -f1)"
	awk -v start="${start:-0}" 'NR > start && /^```text title="Output"/ { on = 1; next } on && /^```/ { exit } on { print }' \
		"$page" > "$dir/expected.txt"
	if [ ! -s "$dir/src/$main.java" ] || { [ -z "$skip" ] && [ ! -s "$dir/expected.txt" ]; }; then
		echo "FAIL $page: needs a ${FENCE}java title=\"$main.java\" block and a ${FENCE}text title=\"Output\" block after it"
		failed=$((failed + 1)); return
	fi
	if [ "$mode" = finish ]; then cp="$(cat "$dir/cp.txt")"; else
	core="$(core_jar "$home")" || exit 1
	# each plug-in's own jar before its lib/ (a plug-in jar may replace classes of its libraries: the Protégé
	# plug-in's does, #691), then its other jars and its resource folders
	# shellcheck disable=SC2086 # homes are paths without spaces
	cp="$core:$home/lib/*:$(for h in $homes; do for pd in "$h"/plugins/*/; do
		pd="${pd%/}"; find "$pd" -maxdepth 1 -name '*.jar' | sort; find "$pd/lib" -name '*.jar' 2>/dev/null | sort
		find "$pd" -mindepth 2 -name '*.jar' -not -path "$pd/lib/*" | sort
		# the folders plugin.xml declares as resource libraries (resources/, or the plug-in folder itself for
		# PR-OWL 2 RL, whose pr-owl/pr-owl2rl.owl is then found locally instead of on the web, #695)
		if [ -f "$pd/plugin.xml" ]; then { grep -o '<library[^>]*type="resources"[^>]*>' "$pd/plugin.xml" || true; } \
			| sed -n 's/.* path="\([^"]*\)".*/\1/p' | while IFS= read -r rp; do
				rp="${rp%/}"; rp="${rp#./}"; rp="${rp#.}"; if [ -d "$pd/$rp" ]; then echo "$pd${rp:+/$rp}"; fi
			done; fi
	done; done | awk '!seen[$0]++' | tr '\n' ':')"
	fi
	if [ "$mode" = prepare ]; then
		printf '%s\n' "$cp" > "$dir/cp.txt"
		# runs in the shared JVM (RunAll.java) unless it needs Java options, a display, the download's folder, is
		# skipped, calls System.exit (which would end the shared JVM) or writes to FileDescriptor.out (which
		# is not the System.out the harness captures)
		if [ -z "$jvm$display$rundir$skip" ] && ! grep -qE 'System\.exit|FileDescriptor' "$dir/src/$main.java"; then
			printf '%s\t%s\t%s\n' "$dir" "$main" "$args" >> "$WORK/shared.txt"
		fi
		return
	fi
	tc0="${EPOCHREALTIME:-$SECONDS}"
	if [ "$mode" = finish ]; then
		if [ ! -f "$dir/classes/$main.class" ]; then
			echo "FAIL $page ($main): does not compile"; sed 's/^/   /' "$dir/javac.err" | head -20
			failed=$((failed + 1)); return
		fi
	elif ! javac -nowarn -encoding UTF-8 -d "$dir/classes" -cp "$cp" "$dir/src/$main.java" 2> "$dir/javac.err"; then
		echo "FAIL $page ($main): does not compile"; sed 's/^/   /' "$dir/javac.err" | head -20
		failed=$((failed + 1)); return
	fi
	tc1="${EPOCHREALTIME:-$SECONDS}"
	# a skipped program is still compiled, so that it keeps up with the API
	if [ -n "$skip" ]; then
		echo "SKIP $page ($main): $skip"; skipped=$((skipped + 1)); return
	fi
	if [ "$display" = yes ]; then
		headless=false
		# no display (a CI machine): a virtual one; apple.awt.UIElement keeps a Mac's Dock and focus untouched
		if [ "$(uname)" != Darwin ] && [ -z "${DISPLAY:-}" ]; then
			if command -v xvfb-run > /dev/null; then wrap="xvfb-run -a"; else
				echo "SKIP $page ($main): needs a display, and there is no xvfb-run"; skipped=$((skipped + 1)); return
			fi
		fi
		jvm="$jvm -Dapple.awt.UIElement=true"
	fi
	# a program that waits for a dialog nobody sees must not hang the build
	command -v timeout > /dev/null && wrap="timeout ${API_TUTORIAL_TIMEOUT:-600} $wrap"
	if [ "$rundir" = download ]; then
		rundir="$home"
		# shellcheck disable=SC2086 # the * in args matches the plug-in's version
		args="$(cd "$home" && echo $args)"
	else
		rundir="$ROOT"
	fi
	if [ -f "$dir/shared.rc" ]; then
		# it ran in the shared JVM: its output is in actual.txt, its errors in java.err
		if [ "$(cat "$dir/shared.rc")" != 0 ]; then
			echo "FAIL $page ($main): the program failed"; tail -20 "$dir/java.err" | sed 's/^/   /'
			failed=$((failed + 1)); return
		fi
	# shellcheck disable=SC2086 # args, jvm and wrap are space-separated words without spaces
	elif ! (cd "$rundir" && $wrap java $jvm -Djava.awt.headless=$headless -Dlog4j.configuration=file:/dev/null \
		-cp "$dir/classes:$cp" "$main" $args > "$dir/actual.txt" 2> "$dir/java.err"); then
		echo "FAIL $page ($main): the program failed"; tail -20 "$dir/java.err" | sed 's/^/   /'
		failed=$((failed + 1)); return
	fi
	# seconds of javac and of java, for the profile at the end (#2688)
	echo "$tc0 $tc1 ${EPOCHREALTIME:-$SECONDS} $(basename "$dir")" >> "$WORK/phases.txt"
	if diff -u "$dir/expected.txt" "$dir/actual.txt" > "$dir/diff.txt"; then
		echo "OK   $page ($main, $plugin)"; ok=$((ok + 1))
	else
		echo "FAIL $page ($main): the output differs from the page (- page, + program)"; sed 's/^/   /' "$dir/diff.txt"
		failed=$((failed + 1))
	fi
}

# Two passes (#2688): prepare every program (its source and class path), compile all of them in one JVM, then run
# each one. API_TUTORIAL_ONE_BY_ONE=1 compiles with a javac per program, as before.
pass() {
	local mode="$1" page name markers marker main t0
	for page in docs/tutorials/*-api.md; do
		[ -f "$page" ] || continue
		case "$page" in *"${FILTER:-}"*) ;; *) continue ;; esac
		name="$(basename "$page" .md)"
		markers="$(grep -oE '<!--[[:space:]]*api-tutorial:[^>]*-->' "$page" || true)"
		if [ -z "$markers" ]; then
			if [ "$mode" != finish ]; then
				echo "FAIL $page: no <!-- api-tutorial: plugin=... main=... --> marker"; failed=$((failed + 1))
			fi
			continue
		fi
		# a page may show several programs, one marker each (#691); each runs in its own folder
		while IFS= read -r marker; do
			main="$(echo "$marker" | sed -nE 's/.*main=([A-Za-z0-9_]+).*/\1/p')"
			t0=$SECONDS
			run_program "$page" "$marker" "$WORK/$name/${main:-unnamed}" "$mode" < /dev/null
			if [ "$mode" != prepare ]; then echo "$((SECONDS - t0)) $name/${main:-unnamed}" >> "$WORK/timings.txt"; fi
			if [ "$mode" = prepare ]; then echo "$WORK/$name/${main:-unnamed}" >> "$WORK/manifest.txt"; fi
		done <<< "$markers"
	done
}
FILTER="${1:-}"
if [ -n "${API_TUTORIAL_ONE_BY_ONE:-}" ]; then
	pass both
else
	: > "$WORK/manifest.txt"; : > "$WORK/shared.txt"
	pass prepare
	# only the programs that were prepared
	: > "$WORK/prepared.txt"
	while IFS= read -r d; do [ -f "$d/cp.txt" ] && echo "$d" >> "$WORK/prepared.txt"; done < "$WORK/manifest.txt" || true
	tj0="${EPOCHREALTIME:-$SECONDS}"
	if [ -s "$WORK/prepared.txt" ]; then java "$ROOT/tools/plugin-check/CompileAll.java" "$WORK/prepared.txt"; fi
	echo "== Compiled $(wc -l < "$WORK/prepared.txt" | tr -d ' ') programs in one JVM, $(awk -v a="$tj0" -v b="${EPOCHREALTIME:-$SECONDS}" 'BEGIN { printf "%.0f", b - a }') s"
	if [ "${API_TUTORIAL_SHARED_JVM:-1}" != 0 ] && [ -s "$WORK/shared.txt" ]; then
		# only the programs that compiled
		: > "$WORK/shared-ok.txt"
		while IFS=$'\t' read -r d m a; do [ -f "$d/classes/$m.class" ] && printf '%s\t%s\t%s\n' "$d" "$m" "$a" >> "$WORK/shared-ok.txt"; done < "$WORK/shared.txt" || true
		ts0="${EPOCHREALTIME:-$SECONDS}"
		(cd "$ROOT" && java -Djava.awt.headless=true -Dlog4j.configuration=file:/dev/null "$ROOT/tools/plugin-check/RunAll.java" "$WORK/shared-ok.txt") || true
		echo "== Ran $(wc -l < "$WORK/shared-ok.txt" | tr -d ' ') programs in one JVM, $(awk -v a="$ts0" -v b="${EPOCHREALTIME:-$SECONDS}" 'BEGIN { printf "%.0f", b - a }') s"
	fi
	pass finish
fi
# where the time went (#2688): the slowest programs, seconds each (compile and run), and the total
if [ -s "$WORK/timings.txt" ]; then
	echo "== Slowest programs (s)"
	sort -rn "$WORK/timings.txt" | head -8 | sed 's/^/   /'
	echo "   total $(awk '{ t += $1 } END { print t }' "$WORK/timings.txt") s over $(wc -l < "$WORK/timings.txt" | tr -d ' ') programs"
fi
if [ -s "$WORK/phases.txt" ]; then
	awk '{ c += $2 - $1; r += $3 - $2; n++ } END { printf "   javac %.0f s, java %.0f s, over %d programs that ran\n", c, r, n }' "$WORK/phases.txt"
fi
echo "ok=$ok failed=$failed skipped=$skipped"
[ $failed -eq 0 ]
