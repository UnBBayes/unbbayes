#!/bin/sh
# Builds every supported plug-in (tier "supported" of tools/release/announce/plugins.tsv, the verified list of #916)
# in one Maven reactor, and unpacks each plug-in's dist zip into target/desktop-plugins/, one folder per plug-in,
# which package.sh app-image puts in the app's plugins/ (issue #1781).
#
#   tools/release/desktop/build-plugins.sh
#
# The reactor is modules/pom.xml, limited to those plug-ins plus what they need (-am), so nothing is installed into
# ~/.m2. Each module compiles against the core its own pom names (unbbayes.core.version): the released core for a
# release build, the SNAPSHOT of main otherwise. Needs Maven and a JDK 21.
#
# Environment:
#   MVN   the Maven command (default: mvn); pass the build lock on the Mac: MVN="core/mvnlock.sh mvn"
#   OUT   output folder (default: target/desktop-plugins at the repository root)
set -eu

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
OUT=${OUT:-"$ROOT/target/desktop-plugins"}
MVN=${MVN:-mvn}

ids=$(awk -F'\t' '!/^#/ && $2 == "supported" { printf "%s%s", sep, $1; sep = "," }' "$ROOT/tools/release/announce/plugins.tsv")
[ -n "$ids" ] || { echo "build-plugins.sh: no supported plug-ins in plugins.tsv" >&2; exit 1; }

# -Dassembly.ignoreMissingDescriptor: -am pulls in a library module (Protégé jars) that has no dist.xml
# shellcheck disable=SC2086
(cd "$ROOT" && $MVN -B -DskipTests -Dassembly.ignoreMissingDescriptor=true -f modules/pom.xml -pl "$ids" -am package assembly:single)

rm -rf "$OUT"
mkdir -p "$OUT"
for id in $(echo "$ids" | tr , ' '); do
	zip=$(ls "$ROOT/modules/$id"/target/*-dist.zip 2>/dev/null | head -n 1)
	[ -n "$zip" ] || { echo "build-plugins.sh: no dist zip for $id" >&2; exit 1; }
	unzip -q -o "$zip" -d "$OUT"
done
echo "build-plugins.sh: $(echo "$ids" | tr , '\n' | wc -l | tr -d ' ') plug-ins in $OUT"
