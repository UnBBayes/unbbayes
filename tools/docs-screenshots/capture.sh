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
set -eo pipefail
SCENARIO="${1:?scenario class, e.g. FirstNetworkTutorial}"; NET="${2:?network file}"; OUT="${3:?image folder}"
case "${4:-en}" in en) LOCALE="-Duser.language=en -Duser.country=US" ;; pt) LOCALE="-Duser.language=pt -Duser.country=BR" ;;
	*) echo "language must be en or pt"; exit 2 ;; esac
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; HERE="$ROOT/tools/docs-screenshots"
cd "$ROOT"

if [ -n "$UNBBAYES_HOME" ]; then
	HOME_DIR="$(cd "$UNBBAYES_HOME" && pwd)"
	CP="$(ls "$HOME_DIR"/unbbayes-*.jar | head -1):$HOME_DIR/lib/*"
else
	HOME_DIR="$ROOT"
	mvn -B -q -DskipTests package
	mvn -B -q dependency:build-classpath -Dmdep.outputFile=target/screenshots-cp.txt >/dev/null
	CP="$(ls target/unbbayes-*.jar | grep -v -- '-dist' | head -1):$(cat target/screenshots-cp.txt)"
fi
# java -jar opens the packages the jar's manifest lists in Add-Opens (the Protégé plug-in needs them); -cp
# does not, so pass them on
OPENS=""
for p in $(unzip -p "${CP%%:*}" META-INF/MANIFEST.MF 2>/dev/null | tr -d '\r' | sed -n 's/^Add-Opens: //p'); do
	OPENS="$OPENS --add-opens=$p=ALL-UNNAMED"
done
CLASSES="$(mktemp -d)"
javac -nowarn -d "$CLASSES" -cp "$CP" "$HERE"/*.java

for theme in light dark; do
	rm -rf "$OUT/$theme"
	# plug-ins and config are read from the repository folder, or from UNBBAYES_HOME
	java $OPENS -Dunbbayes.theme=$theme $LOCALE -Dunbbayes.home="$HOME_DIR" \
		-Dapple.laf.useScreenMenuBar=false -cp "$CLASSES:$CP" "$SCENARIO" "$OUT/$theme" "$NET" 2>&1 \
		| grep -E '^wrote|Exception|Error' | grep -v DEBUG
done
if command -v pngquant >/dev/null; then
	pngquant --force --skip-if-larger --ext .png --quality 80-95 "$OUT"/*/*.png || true
fi
du -sh "$OUT"/light "$OUT"/dark
