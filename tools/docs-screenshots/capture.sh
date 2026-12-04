#!/usr/bin/env bash
# Regenerates documentation screenshots from the current code, in the light and the dark theme (#411).
#
# Usage, from the repository root:
#   tools/docs-screenshots/capture.sh <Scenario> <network-file> <docs-image-folder> [en|pt]
#   e.g. tools/docs-screenshots/capture.sh FirstNetworkTutorial examples/bn/net/asia.net \
#          docs/assets/tutorials/first-network
# Writes <folder>/light/*.png and <folder>/dark/*.png, with the interface in English (default) or Portuguese. Needs a display (on Linux: xvfb-run -a ...).
# If pngquant is installed, the images are compressed (lossy, visually identical for UI screenshots).
set -eo pipefail
SCENARIO="${1:?scenario class, e.g. FirstNetworkTutorial}"; NET="${2:?network file}"; OUT="${3:?image folder}"
case "${4:-en}" in en) LOCALE="-Duser.language=en -Duser.country=US" ;; pt) LOCALE="-Duser.language=pt -Duser.country=BR" ;;
	*) echo "language must be en or pt"; exit 2 ;; esac
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"; HERE="$ROOT/tools/docs-screenshots"
cd "$ROOT"

mvn -B -q -DskipTests package
mvn -B -q dependency:build-classpath -Dmdep.outputFile=target/screenshots-cp.txt >/dev/null
CP="$(ls target/unbbayes-*.jar | grep -v -- '-dist' | head -1):$(cat target/screenshots-cp.txt)"
CLASSES="$(mktemp -d)"
javac -nowarn -d "$CLASSES" -cp "$CP" "$HERE"/*.java

for theme in light dark; do
	rm -rf "$OUT/$theme"
	# plug-ins and config are read from the repository folder
	java -Dunbbayes.theme=$theme $LOCALE -Dunbbayes.home="$ROOT" \
		-Dapple.laf.useScreenMenuBar=false -cp "$CLASSES:$CP" "$SCENARIO" "$OUT/$theme" "$NET" 2>&1 \
		| grep -E '^wrote|Exception|Error' | grep -v DEBUG
done
if command -v pngquant >/dev/null; then
	pngquant --force --skip-if-larger --ext .png --quality 80-95 "$OUT"/*/*.png || true
fi
du -sh "$OUT"/light "$OUT"/dark
