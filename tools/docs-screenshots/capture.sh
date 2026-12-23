#!/usr/bin/env bash
# Regenerates documentation screenshots from the current code, in the light and the dark theme (#411).
#
# Usage, from the repository root:
#   tools/docs-screenshots/capture.sh <Scenario> <network-file> <docs-image-folder> [en|pt]
#   e.g. tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net \
#          docs/assets/tutorials/first-network
# Writes <folder>/light/*.png and <folder>/dark/*.png, with the interface in English (default) or Portuguese. Needs a display (on Linux: xvfb-run -a ...).
# If pngquant is installed, the images are compressed (lossy, visually identical for UI screenshots).
#
# Plug-in tutorials (#443) run UnBBayes the way a user installs it: set UNBBAYES_HOME to an unpacked
# download with the plug-in's ZIP extracted into its plugins folder, e.g. one that
# tools/plugin-check/check-plugins.sh prepared:
#   UNBBAYES_HOME=target/plugin-check/check/unbbayes.learning-1.3.9-SNAPSHOT-dist \
#     tools/docs-screenshots/capture.sh LearningTutorial modules/unbbayes.learning/examples/Chest_Clinic.txt \
#     docs/assets/tutorials/learning
# The scenario then runs on that download's jar and finds the plug-in through its plugins folder only.
#
# Other environment variables (optional):
#   UNBBAYES_SRC  another checkout to build and run instead of this one, e.g. an old commit for
#                 "before" shots (capture-before.sh sets it). The scenarios still come from this folder.
#   SCENARIO_LOG  a file that gets everything the scenario prints, not only the "wrote" lines (the first-use known-answer
#                 checks of tools/first-use read it, #1850).
#   THEMES        the themes to shoot, default "light dark". Builds older than the themes (#7) take "light".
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
SCENARIO="${1:?scenario class, e.g. FirstNetworkTutorial}"; NET="${2:?network file}"; OUT="${3:?image folder}"
case "${4:-en}" in en) LOCALE="-Duser.language=en -Duser.country=US" ;; pt) LOCALE="-Duser.language=pt -Duser.country=BR" ;;
	*) echo "language must be en or pt"; exit 2 ;; esac
HERE="$(cd "$(dirname "$0")" && pwd)"
case "$OUT" in /*) ;; *) OUT="$PWD/$OUT" ;; esac
case "$NET" in /*) ;; *) NET="$PWD/$NET" ;; esac
if [ -n "$UNBBAYES_HOME" ]; then UNBBAYES_HOME="$(cd "$UNBBAYES_HOME" && pwd)"; fi
ROOT="${UNBBAYES_SRC:-$(cd "$HERE/../.." && pwd)}"
cd "$ROOT"

if [ -n "$UNBBAYES_HOME" ]; then
	HOME_DIR="$(cd "$UNBBAYES_HOME" && pwd)"
	CORE_JAR="$(core_jar "$HOME_DIR")" || exit 1
	CP="$CORE_JAR:$HOME_DIR/lib/*"
else
	HOME_DIR="$ROOT"
	mvn -B -q -DskipTests package
	mvn -B -q dependency:build-classpath -Dmdep.outputFile=target/screenshots-cp.txt >/dev/null
	# the jar just built: target/ can also hold jars of earlier versions (e.g. after a version bump)
	JAR="$(ls -t target/unbbayes-*.jar | grep -v -e '-dist' -e '-sources' -e '-javadoc' -e '-tests' | head -1)"
	CP="$JAR:$(cat target/screenshots-cp.txt)"
fi
# java -jar opens the packages the jar's manifest lists in Add-Opens (the Protégé plug-in needs them); -cp
# does not, so pass them on
OPENS=""
for p in $(unzip -p "${CP%%:*}" META-INF/MANIFEST.MF 2>/dev/null | tr -d '\r' | sed -n 's/^Add-Opens: //p'); do
	OPENS="$OPENS --add-opens=$p=ALL-UNNAMED"
done
CLASSES="$(mktemp -d)"
javac -nowarn -d "$CLASSES" -cp "$CP" "$HERE"/*.java

for theme in ${THEMES:-light dark}; do
	rm -rf "$OUT/$theme"
	# plug-ins and config are read from the repository folder, or from UNBBAYES_HOME
	java $OPENS -Dunbbayes.theme=$theme $LOCALE -Dunbbayes.home="$HOME_DIR" \
		-Dapple.laf.useScreenMenuBar=false -cp "$CLASSES:$CP" "$SCENARIO" "$OUT/$theme" "$NET" 2>&1 \
		| { if [ -n "${SCENARIO_LOG:-}" ]; then tee -a "$SCENARIO_LOG"; else cat; fi; } \
		| grep -E '^wrote|Exception|Error' | grep -v DEBUG
done
if command -v pngquant >/dev/null; then
	pngquant --force --skip-if-larger --ext .png --quality 80-95 "$OUT"/*/*.png || true
fi
for theme in ${THEMES:-light dark}; do du -sh "$OUT/$theme"; done
