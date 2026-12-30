#!/usr/bin/env bash
# Installs every module's plug-in ZIP into a fresh unpacked UnBBayes download, the way the install
# instructions tell users to, and checks that each plug-in loads (issue #409, release bar #408).
#
# Usage, from the repository root:
#   tools/plugin-check/check-plugins.sh            # build everything, then check
#   tools/plugin-check/check-plugins.sh --no-build # check the ZIPs already in */target
#   ... --loader jpf|own|both|together             # which plug-in loader (#2395); without it, UnBBayes' default (ours)
#
# With --loader both, each ZIP is checked with each loader on the same installed download, and the two must agree:
# the verdict, the plug-ins that start, the file that each class named by a plugin.xml or seen in more than one place
# comes from, and the same for resources. Any difference is printed as DIFF and fails the check, known failure or not.
# It also installs all the ZIPs together and compares there. Run it with Java 21 and with Java 25 (CI does).
# --loader together is the light form for every pull request (CI time): each ZIP with our loader alone, and
# the comparison only in the download with all the ZIPs. The nightly Build runs both.
# For each ZIP it prints OK, FAIL (with the reasons) or SKIP (the ZIP has no plugin.xml: a stand-alone
# program, not a plug-in), then a summary. Exits 1 if any plug-in fails.
# Plug-ins listed in known-failures.txt (with their issue) are reported as KNOWN and don't fail
# the check; a listed plug-in that loads fails it ("FIXED"), so the list stays current.
# The check itself is unbbayes.tools.PluginLoadCheck (src/test/java).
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
WORK="$ROOT/target/plugin-check"
cd "$ROOT"
T0=$SECONDS
phase() { echo "   [$((SECONDS - T0)) s since the start] $1"; }

# Only the modules the aggregator builds (#148); the others are listed in modules/README.md
MODULES="$(sed -n 's:.*<module>\(.*\)</module>.*:\1:p' modules/pom.xml)"

BUILD=1; LOADER=""
while [ $# -gt 0 ]; do
	case "$1" in
		--no-build) BUILD="" ;;
		--loader) LOADER="${2:-}"; shift
			case "$LOADER" in jpf|own|both|together) ;; *) echo "--loader takes jpf, own, both or together" >&2; exit 2 ;; esac ;;
		*) echo "unknown argument: $1" >&2; exit 2 ;;
	esac
	shift
done

if [ -n "$BUILD" ]; then
	echo "== Building the core download and the modules"
	# install compiles the test classes too (-DskipTests skips only running them): the check lives there
	mvn -B -q -DskipTests install org.apache.maven.plugins:maven-assembly-plugin:single
	# -fae: a module that does not build is reported below (its ZIP is missing), the others still get checked
	phase "core built"
	mvn -B -q -T 1C -fae -DskipTests -f modules/pom.xml install > "$ROOT/target/modules-build.log" 2>&1 \
		|| { echo "  some modules do not build:"; grep -E 'Failed to execute goal' "$ROOT/target/modules-build.log" \
			| sed -E 's/.*on project ([^:]+):.*/    \1/' | sort -u; }
	phase "modules built"
	echo "== Packaging each module's ZIP"
	# assembly:single (called by its full name, so Maven does not look the 'assembly' prefix up in
	# Maven Central's metadata, which failed under load, #1245) is not bound to a phase, and the aggregator has no descriptor of its own
	for m in $MODULES; do rm -f "modules/$m"/target/*.zip; done
	# One Maven run for all modules (-T 1C, -fn: with -fae Maven skips the modules that depend on a failed one, and
	# 4 ZIPs were lost) instead of a Maven JVM per module: 36 JVM starts took 55 s of the 99 s this step takes on a
	# hosted runner (#2688). -fn makes Maven exit 0 whatever failed, so the modules without a ZIP are found by
	# looking for the ZIP (a parent project, packaging pom, has none and is not listed); the reason is the module's
	# own error line in the log.
	for m in $MODULES; do mkdir -p "modules/$m/target"; done
	mvn -B -q -T 1C -fn -f modules/pom.xml org.apache.maven.plugins:maven-assembly-plugin:single >"$ROOT/target/modules-assembly.log" 2>&1 || true
	for m in $MODULES; do
		grep -q "<packaging>pom</packaging>" "modules/$m/pom.xml" && continue
		ls "modules/$m"/target/*.zip > /dev/null 2>&1 && continue
		id="$(sed -n '/<parent>/,/<\/parent>/d; s:.*<artifactId>\(.*\)</artifactId>.*:\1:p' "modules/$m/pom.xml" | head -1)"
		# a module whose goal did not fail (a library with no assembly) is not listed, as in the loop this replaced
		why="$(grep -m1 "on project $id:" "$ROOT/target/modules-assembly.log" | sed -E "s/.*on project [^:]+: //" | cut -c1-160)" || why=""
		if [ -n "$why" ]; then echo "  no ZIP for $m: $why"; fi
	done
fi

phase "ZIPs packaged"
# the newest version: target/ may still hold downloads of earlier versions, and checking against one
# of those hides fixes in the core (#601)
CORE_ZIP="$(ls target/unbbayes-*-dist.zip | sort -V | tail -1)"
[ -f "$CORE_ZIP" ] || { echo "No core download in target/; run without --no-build"; exit 2; }

rm -rf "$WORK"; mkdir -p "$WORK/base"
unzip -q "$CORE_ZIP" -d "$WORK/base"
BASE="$(ls -d "$WORK"/base/*/ | head -1)"; BASE="${BASE%/}"

# Extract every ZIP once, and note which plug-in ids each one provides and which ones it imports
ZIPS="$WORK/zips"; mkdir -p "$ZIPS"
: > "$WORK/provides.txt"; : > "$WORK/imports.txt"
for zip in $(for m in $MODULES; do ls "modules/$m"/target/*.zip 2>/dev/null; done | sort); do
	name="$(basename "$zip" .zip)"
	mkdir -p "$ZIPS/$name"; unzip -q "$zip" -d "$ZIPS/$name"
	find "$ZIPS/$name" -name plugin.xml | while read -r descriptor; do
		id="$(grep -oE '<plugin[[:space:]][^>]*id="[^"]+"' "$descriptor" | sed -E 's/.*id="([^"]+)".*/\1/' | head -1)"
		[ -n "$id" ] && echo "$id $name" >> "$WORK/provides.txt"
		grep -oE '<import[^>]*plugin-id="[^"]+"' "$descriptor" | sed -E 's/.*plugin-id="([^"]+)".*/\1/' \
			| while read -r imported; do echo "$name $imported" >> "$WORK/imports.txt"; done
	done
done

phase "ZIPs unpacked"
# Every different file time in a ZIP ($1), one per line
entry_times() {
	unzip -Z -T "$1" | awk '$7 ~ /^[0-9]+\.[0-9]+$/ { print $7 }' | sort -u
}
# A module that sets project.build.outputTimestamp promises the same bytes for the same commit (#3058): every entry of its
# ZIP, and of its own jar inside, has that one time. A plug-in too old for the setting, or a file added past it, breaks that.
unfixed=()
for m in $MODULES; do
	grep -q "<project.build.outputTimestamp>" "modules/$m/pom.xml" || continue
	for archive in "modules/$m"/target/*.zip "modules/$m"/target/"$m"-*.jar; do
		case "$archive" in *-tests.jar|*-sources.jar|*-javadoc.jar) continue ;; esac
		# a module that makes no ZIP of its own (the MEBN 2.0 editor, which ships in MEBN's) has only its jar to check
		if [[ "$archive" == *'/*.zip' ]] && grep -q "<assembly.skipAssembly>true<" "modules/$m/pom.xml"; then continue; fi
		times="$([ -f "$archive" ] && entry_times "$archive")" || times=""
		[ "$(echo "$times" | grep -c .)" -eq 1 ] || unfixed+=("$archive: $(echo $times | cut -c1-80)")
	done
done

# The MEBN 2.0 editor ships in the MEBN plug-in's ZIP (#2967): its descriptor and its jar in a folder of their own, and its
# classes in no other download and in no other jar.
early=()
editor="$(find "$ZIPS"/unbbayes.prs.mebn-*-dist -path '*/unbbayes.prs.mebn.editor/*' -type f 2>/dev/null | sed 's:.*/::' | sort | tr '\n' ' ')"
case "$editor" in
	"plugin.xml unbbayes.prs.mebn.editor-"*.jar" ") ;;
	*) early+=("MEBN's ZIP lacks the editor's plugin.xml and jar (found: ${editor:-nothing})") ;;
esac
# The editor and MEBN ask for the same major version of the core: with a different one, the editor doesn't load and nothing says so.
core_major() {
	sed -n 's:.*plugin-id="unbbayes.util.extension.core" plugin-version="\([0-9]*\)\..*:\1:p' "$1" 2>/dev/null | head -1
}
mebn_major="$(core_major "$(ls -d "$ZIPS"/unbbayes.prs.mebn-*-dist/unbbayes.prs.mebn-*/plugin.xml 2>/dev/null | head -1)")"
editor_major="$(core_major "$(ls -d "$ZIPS"/unbbayes.prs.mebn-*-dist/unbbayes.prs.mebn.editor/plugin.xml 2>/dev/null | head -1)")"
if [ -z "$mebn_major" ] || [ "$mebn_major" != "$editor_major" ]; then
	early+=("MEBN asks for core ${mebn_major:-?}.x and the editor for ${editor_major:-?}.x: they must name the same major version")
fi
while IFS= read -r jar; do
	case "$jar" in
		*/unbbayes.prs.mebn-*-dist/unbbayes.prs.mebn.editor/unbbayes.prs.mebn.editor-*.jar) continue ;;
		*/unbbayes.prs.mebn.editor-*.jar) early+=("in another place: ${jar#"$WORK"/}"); continue ;;
	esac
	# no grep -q: it would end the pipe early, and pipefail would call that a failure
	if unzip -Z1 "$jar" 2>/dev/null | grep '^unbbayes/gui/mebn/editor/' > /dev/null; then early+=("in another jar: ${jar#"$WORK"/}"); fi
done < <(find "$ZIPS" "$BASE" -name 'unbbayes*.jar')

# The ZIPs a ZIP needs: those providing its imports, transitively (the core's own plug-ins are already there)
requires() {
	local name="$1" seen="$2"
	for imported in $(awk -v n="$name" '$1 == n { print $2 }' "$WORK/imports.txt"); do
		for provider in $(awk -v i="$imported" '$1 == i { print $2 }' "$WORK/provides.txt"); do
			case " $seen " in *" $provider "*) continue ;; esac
			seen="$seen $provider"
			seen="$(requires "$provider" "$seen")"
		done
	done
	echo "$seen"
}

# known-failures.txt: artifact id -> issue (comments and blank lines ignored)
KNOWN_FILE="$ROOT/tools/plugin-check/known-failures.txt"
known_issue() {
	[ -f "$KNOWN_FILE" ] || return 0
	awk -v id="$1" '$1 == id { print $2 }' "$KNOWN_FILE"
}
# the artifact id of a ZIP folder: its name without "-<version>-dist"
artifact_of() {
	echo "$1" | sed -E 's/-[0-9][^-]*(-SNAPSHOT)?-dist$//'
}

# Jars that are in one folder of a ZIP in two versions (e.g. foo-1.2.1.jar and foo-1.3.3.jar): the ZIP
# packed old builds left in target/, and which class wins depends on class-path order (#684)
duplicate_jars() {
	find "$1" -name '*.jar' | while read -r j; do
		echo "$(dirname "$j")/$(basename "$j" | sed -E 's/-[0-9][^-]*(-SNAPSHOT)?\.jar$//')"
	done | sort | uniq -d | sed "s:^$1::"
}

# The jar names of this repository's own artifacts (core and modules), as an extended regex alternation
OWN_JARS="$( { echo unbbayes; for m in $MODULES; do
	sed -n '/<parent>/,/<\/parent>/d; s:.*<artifactId>\(.*\)</artifactId>.*:\1:p' "modules/$m/pom.xml" | head -1
done; } | sort -u | sed 's/\./\\./g' | paste -sd '|' -)"

# Starts the load check of one installed download ($1) in its own JVM: the verdict goes to check.out, its errors to
# check.err and its exit code to check.rc. Run in the background below; the folders to check are in check.args.
# The user's plug-in folder is one inside the download, so that what is installed on this computer is never loaded.
# $3 (jpf or own, else the default) is the loader; with a suffix $4, the files are check$4.out etc. and check$4.report.
run_check() {
	local home="$1" jar="$2" loader="$3" suffix="$4" report="$5" folders=() folder options=() rc=0
	while IFS= read -r folder; do folders+=("$folder"); done < "$home/check.args"
	if [ -n "$loader" ]; then options+=("-Dunbbayes.plugin.loader=$loader"); fi
	if [ -n "$report" ]; then options+=("-Dplugin.check.report=$home/check$suffix.report"); fi
	java -Djava.awt.headless=true -Dunbbayes.home="$home" -Dunbbayes.user.plugins="$home/user-plugins" \
		-Dlog4j.configuration=file:/dev/null ${options[@]+"${options[@]}"} \
		-cp "$jar:$home/lib/*:$ROOT/target/test-classes" unbbayes.tools.PluginLoadCheck "${folders[@]}" \
		> "$home/check$suffix.out" 2> "$home/check$suffix.err" || rc=$?
	echo "$rc" > "$home/check$suffix.rc"
}
# Whether the download of this name is checked with both loaders and compared
compared() {
	[ "$LOADER" = both ] || { [ "$LOADER" = together ] && [ "$1" = all-together ]; }
}
load_check() {
	local home="$1" jar="$2" rc=0
	if ! compared "$(basename "$home")"; then
		local loader="$LOADER"
		[ "$loader" != together ] || loader=own
		run_check "$home" "$jar" "$loader" ""
		return
	fi
	run_check "$home" "$jar" jpf "" report
	run_check "$home" "$jar" own -own report
	java -Djava.awt.headless=true -cp "$jar:$home/lib/*:$ROOT/target/test-classes" unbbayes.tools.PluginLoadCheck \
		--compare jpf "$home/check.report" own "$home/check-own.report" > "$home/compare.out" 2>&1 || rc=$?
	echo "$rc" > "$home/compare.rc"
}
# How many load checks run at a time (#2753): one per processor, at most 4 (each JVM checks its own download folder, so
# they share nothing). PLUGIN_CHECK_JOBS=1 runs them one after the other.
JOBS="${PLUGIN_CHECK_JOBS:-$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 1)}"
if [ "$JOBS" -gt 4 ]; then JOBS=4; fi

ok=0; failed=0; skipped=0; known=0; summary=()
for archive in ${unfixed[@]+"${unfixed[@]}"}; do
	failed=$((failed + 1)); summary+=("FAIL ${archive%%:*}: its files do not all have one fixed time (#3058)")
	echo "-- FAIL $archive (expected one fixed time for all entries, #3058)"
done
for jar in ${early[@]+"${early[@]}"}; do
	failed=$((failed + 1)); summary+=("FAIL the MEBN 2.0 editor: $jar (#2967)")
	echo "-- FAIL the MEBN 2.0 editor: $jar (#2967)"
done
# First pass: the ZIPs that need no load check (skipped, or with a packaging fault), and an installed download per other ZIP
# with its load check started. Second pass (below): the verdicts of those checks, in the order of the ZIPs.
started=()
for zipdir in "$ZIPS"/*/; do
	name="$(basename "$zipdir")"
	if ! find "$zipdir" -name plugin.xml | grep -q .; then
		skipped=$((skipped + 1)); summary+=("SKIP $name (no plugin.xml: not a plug-in)")
		continue
	fi
	# A packaging fault, not a load failure: known-failures.txt does not cover it. Any jar in two versions
	# fails the check. An UnBBayes jar (a module of this repository) means old builds were packed (#684);
	# a third-party library means two dependencies bring different versions of it, and the module's pom
	# must keep one (#685)
	dups="$(duplicate_jars "$zipdir")"
	own="$(echo "$dups" | grep -E "/($OWN_JARS)$" || true)"
	if [ -n "$own" ]; then
		failed=$((failed + 1)); summary+=("FAIL $name: two versions of the same plug-in jar (#684)")
		echo "-- FAIL $name: two versions of the same plug-in jar in one folder (#684); build with clean"
		echo "$own" | sed 's/^/   /'
		continue
	fi
	others="$(echo "$dups" | grep -vE "/($OWN_JARS)$" | grep . || true)"
	if [ -n "$others" ]; then
		failed=$((failed + 1)); summary+=("FAIL $name: two versions of a library (#685)")
		echo "-- FAIL $name: two versions of a library in one folder (#685); exclude one in the module's pom"
		echo "$others" | sed 's/^/   /'
		continue
	fi
	home="$WORK/check/$name"; mkdir -p "$WORK/check"
	cp -R "$BASE" "$home"
	# the output files exist from the start, so a check that dies at once is still reported below by its plug-in's name
	: > "$home/check.args"; : > "$home/check.out"; : > "$home/check.err"
	for entry in "$zipdir"*; do
		cp -R "$entry" "$home/plugins/"
		echo "$home/plugins/$(basename "$entry")" >> "$home/check.args"
	done
	# prerequisites: installed too, but only this ZIP's own plug-ins are checked
	extra=""
	for dependency in $(requires "$name" "$name"); do
		[ "$dependency" = "$name" ] && continue
		cp -R "$ZIPS/$dependency"/* "$home/plugins/"
		extra="$extra $dependency"
	done
	jar="$(core_jar "$home")" || exit 1
	echo "${extra:+ (with$extra)}" > "$home/check.with"
	started+=("$name")
	# a free slot: poll, because `wait -n` needs bash 4.3 and a Mac has 3.2
	while [ "$(jobs -rp | wc -l)" -ge "$JOBS" ]; do sleep 0.05; done
	load_check "$home" "$jar" &
done
# Both loaders: every ZIP's plug-ins in one download too, where plug-ins that import each other's classes meet
all="$WORK/check/all-together"
if compared all-together && [ ${#started[@]} -gt 0 ]; then
	mkdir -p "$WORK/check"; cp -R "$BASE" "$all"
	: > "$all/check.args"
	for name in "${started[@]}"; do
		for entry in "$ZIPS/$name"/*; do
			cp -R "$entry" "$all/plugins/"
			echo "$all/plugins/$(basename "$entry")" >> "$all/check.args"
		done
	done
	jar="$(core_jar "$all")" || exit 1
	echo " (every plug-in ZIP)" > "$all/check.with"
	while [ "$(jobs -rp | wc -l)" -ge "$JOBS" ]; do sleep 0.05; done
	load_check "$all" "$jar" &
	started+=(all-together)
fi
wait

for name in ${started[@]+"${started[@]}"}; do
	home="$WORK/check/$name"
	out="$(cat "$home/check.out")"
	# no check.rc: the check never got to its end, which is a failure
	rc="$(cat "$home/check.rc" 2>/dev/null || echo 1)"
	with="$(cat "$home/check.with")"
	issue="$(known_issue "$(artifact_of "$name")")"
	differs=""
	if compared "$name"; then
		# no compare.rc: the comparison never got to its end, which is a failure
		if [ "$(cat "$home/compare.rc" 2>/dev/null || echo 1)" -ne 0 ]; then differs=1; fi
		sed -n "s/^COMPARED /   $name: compared /p" "$home/compare.out" 2>/dev/null || true
		# the loader that failed gives the exit code and the output below
		if [ $rc -eq 0 ] && [ "$(cat "$home/check-own.rc" 2>/dev/null || echo 1)" -ne 0 ]; then
			rc=1; out="$(cat "$home/check-own.out")"
		fi
	fi
	if [ -n "$differs" ]; then
		failed=$((failed + 1)); summary+=("FAIL $name$with: the two loaders differ")
		echo "-- FAIL $name$with: the two loaders differ"
		grep -E '^DIFF ' "$home/compare.out" | sed 's/^/   /' || cat "$home/compare.out"
		echo "$out" | grep -E '^FAIL ' | sed 's/^FAIL /   /' || true
	elif [ $rc -eq 0 ] && [ -n "$issue" ]; then
		failed=$((failed + 1)); summary+=("FIXED $name$with: loads now; remove it from known-failures.txt ($issue)")
	elif [ $rc -eq 0 ]; then
		ok=$((ok + 1)); summary+=("OK   $name$with")
	elif [ -n "$issue" ]; then
		known=$((known + 1)); summary+=("KNOWN $name$with ($issue)")
		echo "-- KNOWN $name$with ($issue)"
		echo "$out" | grep -E '^FAIL ' | sed 's/^FAIL /   /' || true
	else
		failed=$((failed + 1)); summary+=("FAIL $name$with")
		echo "-- FAIL $name$with"
		# || true: a check that dies before printing a FAIL line must still reach the summary (pipefail)
		echo "$out" | grep -E '^FAIL ' | sed 's/^FAIL /   /' || true
		echo "$out" | grep -qE '^(OK|FAILED) ' || tail -3 "$home/check.err" | sed 's/^/   stderr: /'
	fi
done

phase "every ZIP checked ($((ok + failed + known)) verdicts, one per installed download, $JOBS at a time)"
echo "== Summary${LOADER:+ (loader: $LOADER)}"
printf '%s\n' "${summary[@]}"
echo "ok=$ok failed=$failed known=$known skipped=$skipped"

# A release branch, or a pull request into one: the final ZIPs also link against the released core they target (#2335)
case "$GITHUB_REF $GITHUB_BASE_REF" in
	refs/heads/release/*|*" release/"*) "$ROOT/tools/plugin-check/check-released-core.sh" --release-branch || failed=$((failed + 1)) ;;
esac
[ $failed -eq 0 ]
