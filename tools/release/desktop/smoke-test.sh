#!/bin/sh
# Smoke test of the zero-install desktop app with no system Java (issue #1784): run on each of the four runners of
# .github/workflows/desktop-packages.yml, on the app package.sh app-image built there.
#
#   tools/release/desktop/smoke-test.sh <unzipped app folder> <test classes> <junit jars> <repository>
#
#   <unzipped app folder>  the folder unbbayes-<version>-<platform>.zip unpacks to
#   <test classes>         the core's target/test-classes (PluginLoadCheck and the first tutorial's page test)
#   <junit jars>           a folder with junit and hamcrest-core
#   <repository>           a checkout with mkdocs.yml, docs/get-started/first-network.md, docs/pt/primeira-rede.md and
#                          examples/bn/net/asia.net (the page test reads the page's numbers and the network)
#
# With JAVA_HOME unset and every folder that holds a java launcher taken out of PATH, it runs, headless and with the
# app's own Java (the jlinked runtime inside the app) and the app's jar and lib/:
#   1. unbbayes.tools.PluginLoadCheck on every plug-in in the app's plugins/ (each registered, JPF's integrity check
#      clean, every extension class loads);
#   2. unbbayes.docs.FirstNetworkPageTest: the numbers of the first tutorial (English and Portuguese pages) from the
#      app's code;
#   3. unbbayes.tools.UbfRoundTripCheck: MEBN's standard UBF reader opens and saves one of the app's own examples (#2974);
#   4. check-launcher.sh: the packaged launcher users double-click, its .cfg and a headless run (#2546).
# Any failure exits 1.
set -eu

die() {
	echo "smoke-test.sh: $*" >&2
	exit 1
}

[ $# -eq 4 ] || die "usage: smoke-test.sh <unzipped app folder> <test classes> <junit jars> <repository>"
app_root=$1 classes=$2 junit=$3 repo=$4
[ -d "$app_root" ] || die "no folder $app_root"
[ -d "$classes/unbbayes/tools" ] || die "no PluginLoadCheck under $classes"

# the app's Java: bin/java of the runtime jpackage put in the app (macOS: UnBBayes.app/Contents/runtime/Contents/Home,
# Linux: UnBBayes/lib/runtime, Windows: UnBBayes/runtime)
java=$(find "$app_root" \( -path '*runtime*/bin/java' -o -path '*runtime*/bin/java.exe' \) -type f | head -n 1)
[ -n "$java" ] || die "no runtime with bin/java in $app_root"
# the app's own folder: the one with the core jar (jpackage's app/, or lib/app on Linux)
jar=$(find "$app_root" -name 'unbbayes-*.jar' ! -name '*-sources*' ! -name '*-javadoc*' ! -name '*-tests*' -type f | head -n 1)
[ -n "$jar" ] || die "no unbbayes-<version>.jar in $app_root"
home=$(dirname "$jar")
[ -d "$home/plugins" ] || die "no plugins/ next to $jar"

# found before PATH is cleaned
win=0
command -v cygpath >/dev/null 2>&1 && win=1

# found before PATH is cleaned: this script's folder (check-launcher.sh), and the tools check-launcher.sh needs
here=$(cd "$(dirname "$0")" && pwd)
ln=$(command -v ln)
tools=$(mktemp -d)

# no system Java: JAVA_HOME unset, and no folder on PATH with a java launcher
unset JAVA_HOME
clean="" removed=""
old_ifs=$IFS
IFS=:
for d in $PATH; do
	if [ -x "$d/java" ] || [ -x "$d/java.exe" ]; then removed="$removed${removed:+:}$d"; continue; fi
	clean="$clean${clean:+:}$d"
done
# a removed folder can also hold the usual tools (/usr/bin on the Linux and macOS runners): link each one that is
# no longer found, never java
PATH=$clean
for t in basename cat dirname find grep head mkdir mktemp rm sed tr; do
	command -v "$t" >/dev/null 2>&1 && continue
	for d in $removed; do
		if [ -x "$d/$t" ]; then "$ln" -s "$d/$t" "$tools/$t"; break; fi
	done
done
IFS=$old_ifs
PATH=$clean${clean:+:}$tools
export PATH
if command -v java >/dev/null 2>&1; then die "a java is still on PATH: $(command -v java)"; fi
echo "smoke-test.sh: no system Java; using $java"

# Windows (Git Bash): Windows paths and ";" for the JVM; elsewhere ":". Each jar by name: a lib/* class path is
# expanded by the java launcher, but naming them keeps one rule for every tool (see package.sh, #1783).
native() {
	if [ $win = 1 ]; then cygpath -w "$1"; else echo "$1"; fi
}
sep=":"
[ $win = 1 ] && sep=";"
cp=$(native "$jar")
for j in "$home"/lib/*.jar "$junit"/*.jar; do
	[ -f "$j" ] && cp="$cp$sep$(native "$j")"
done
cp="$cp$sep$(native "$classes")"

# 1. every bundled plug-in loads
set --
for p in "$home"/plugins/*/; do
	set -- "$@" "$(native "${p%/}")"
done
[ $# -gt 0 ] || die "no plug-in folders in $home/plugins"
echo "smoke-test.sh: PluginLoadCheck on $# plug-ins"
"$java" -Djava.awt.headless=true -Dunbbayes.home="$(native "$home")" -cp "$cp" unbbayes.tools.PluginLoadCheck "$@" ||
	die "PluginLoadCheck failed"

# 2. the first tutorial's numbers
echo "smoke-test.sh: the first tutorial (FirstNetworkPageTest)"
"$java" -Djava.awt.headless=true -Dbasedir="$(native "$repo")" -cp "$cp" org.junit.runner.JUnitCore \
	unbbayes.docs.FirstNetworkPageTest || die "the first tutorial's numbers do not check"

# 3. a MEBN file with the standard reader, which comes inside the MEBN plug-in's ZIP as a plug-in of its own
# MEBN's own example: the PR-OWL 2 plug-ins have files of the same name in a later format, which this reader refuses
ubf=$(find "$home/plugins"/unbbayes.prs.mebn-[0-9]*/examples -name VehicleIdentification.ubf -type f)
[ -f "$ubf" ] || die "not exactly one VehicleIdentification.ubf in the MEBN plug-in's examples: $ubf"
echo "smoke-test.sh: opening and saving a MEBN file (UbfRoundTripCheck)"
"$java" -Djava.awt.headless=true -Dunbbayes.home="$(native "$home")" -cp "$cp" unbbayes.tools.UbfRoundTripCheck \
	"$(native "$ubf")" || die "MEBN's standard UBF reader does not work"

# 4. the packaged launcher, still with no system Java
"$here/check-launcher.sh" "$app_root" "$repo/examples/bn/net/asia.net" || die "the packaged launcher does not work"
echo "smoke-test.sh: OK"
