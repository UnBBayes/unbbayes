#!/bin/sh
# Puts every supported plug-in (tier "supported" of tools/release/announce/plugins.tsv, the verified list of #916) into
# target/desktop-plugins/, one folder per plug-in, which package.sh app-image puts in the app's plugins/ (issue #1781).
#
#   tools/release/desktop/build-plugins.sh              builds them from this checkout, in one Maven reactor
#   tools/release/desktop/build-plugins.sh --published  downloads the published ZIPs, for a release build (#2964)
#
# --published takes the ZIPs in tools/release/announce/published.tsv, checks each SHA-256 before unpacking it, and fails
# if a supported plug-in has no published ZIP there. It needs no Maven and no JDK.
#
# Without it, the reactor is modules/pom.xml, limited to those plug-ins plus what they need (-am), after a run that packages
# the new MEBN editor, so nothing is installed into ~/.m2. Each module compiles against the core its own pom names (unbbayes.core.version), on main the SNAPSHOT.
# Needs Maven and a JDK 21.
#
# plugins.py unpacks both kinds of ZIP: every plug-in folder in them, not only the one the ZIP is named after (#2974).
#
# Environment:
#   MVN   the Maven command (default: mvn); pass the build lock on the Mac: MVN="core/mvnlock.sh mvn"
#   OUT   output folder (default: target/desktop-plugins at the repository root)
#   ZIPS  the folder for the ZIPs (default: target/desktop-plugin-zips). A published ZIP that is already there, with the
#         right SHA-256, is not downloaded again
set -eu

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
OUT=${OUT:-"$ROOT/target/desktop-plugins"}
ZIPS=${ZIPS:-"$ROOT/target/desktop-plugin-zips"}
MVN=${MVN:-mvn}

case "${1:-}" in
--published)
	python3 "$HERE/plugins.py" fetch "$ZIPS"
	python3 "$HERE/plugins.py" assemble "$ZIPS" "$OUT" --published
	exit
	;;
"") ;;
*) echo "usage: build-plugins.sh [--published]" >&2; exit 2 ;;
esac

ids=$(awk -F'\t' '!/^#/ && $2 == "supported" { printf "%s%s", sep, $1; sep = "," }' "$ROOT/tools/release/announce/plugins.tsv")
[ -n "$ids" ] || { echo "build-plugins.sh: no supported plug-ins in plugins.tsv" >&2; exit 1; }

# The new MEBN editor ships in MEBN's ZIP, which takes it from the editor module's target (#2967). That module is built after
# MEBN's, so it is packaged in a run of its own first: in one run, MEBN's ZIP would be made before there is an editor.
(cd "$ROOT" && $MVN -B -DskipTests -f modules/pom.xml -pl unbbayes.prs.mebn.editor -am package)

# -Dassembly.ignoreMissingDescriptor: -am pulls in a library module (Protégé jars) that has no dist.xml
# shellcheck disable=SC2086
(cd "$ROOT" && $MVN -B -DskipTests -Dassembly.ignoreMissingDescriptor=true -f modules/pom.xml -pl "$ids" -am package assembly:single)

rm -rf "$ZIPS"
mkdir -p "$ZIPS"
for id in $(echo "$ids" | tr , ' '); do
	cp "$ROOT/modules/$id"/target/*-dist.zip "$ZIPS/" || { echo "build-plugins.sh: no dist zip for $id" >&2; exit 1; }
done
python3 "$HERE/plugins.py" assemble "$ZIPS" "$OUT"
