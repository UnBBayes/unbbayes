#!/bin/sh
# Check of the packaged launcher of the zero-install desktop app (issue #2546): the binary users double-click, not
# only the runtime inside it. Run by smoke-test.sh on each runner of .github/workflows/desktop-packages.yml.
#
#   tools/release/desktop/check-launcher.sh <unzipped app folder> <asia.net>
#
#   <unzipped app folder>  the folder unbbayes-<version>-<platform>.zip unpacks to
#   <asia.net>             examples/bn/net/asia.net of a checkout
#
# 1. The launcher's UnBBayes.cfg (jpackage writes it next to the app's jar: $APPDIR): main class unbbayes.Main, the
#    release jar first on the class path, every class path entry present, and unbbayes.home set to $APPDIR.
# 2. The launcher itself (macOS UnBBayes.app/Contents/MacOS/UnBBayes, Linux UnBBayes/bin/UnBBayes, Windows
#    UnBBayes/UnBBayes.exe), headless, in text mode: it compiles asia.net and writes the marginals to a file (-o: the
#    Windows launcher has no console), which must hold the lung cancer prior, L=0.055.
# Any failure exits 1.
set -eu

die() {
	echo "check-launcher.sh: $*" >&2
	exit 1
}

[ $# -eq 2 ] || die "usage: check-launcher.sh <unzipped app folder> <asia.net>"
app_root=$1 net=$2
[ -d "$app_root" ] || die "no folder $app_root"
[ -f "$net" ] || die "no network $net"

native() {
	if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else echo "$1"; fi
}

# 1. the .cfg
cfg=$(find "$app_root" -name UnBBayes.cfg -type f | head -n 1)
[ -n "$cfg" ] || die "no UnBBayes.cfg in $app_root"
appdir=$(dirname "$cfg")
jar=$(find "$appdir" -maxdepth 1 -name 'unbbayes-*.jar' ! -name '*-sources*' ! -name '*-javadoc*' ! -name '*-tests*' \
	-type f | head -n 1)
[ -n "$jar" ] || die "no unbbayes-<version>.jar next to $cfg"
# Windows: CRLF, and $APPDIR\lib\x.jar
lines=$(tr -d '\r' < "$cfg" | tr '\\' '/')
main=$(printf '%s\n' "$lines" | sed -n 's/^app\.mainclass=//p')
[ "$main" = unbbayes.Main ] || die "$cfg: main class '$main', expected unbbayes.Main"
first=$(printf '%s\n' "$lines" | sed -n 's/^app\.classpath=//p' | head -n 1)
[ "$first" = "\$APPDIR/$(basename "$jar")" ] || die "$cfg: class path starts with '$first', expected \$APPDIR/$(basename "$jar")"
n=0
for e in $(printf '%s\n' "$lines" | sed -n 's/^app\.classpath=//p'); do
	case $e in \$APPDIR/*) ;; *) die "$cfg: class path entry outside the app: $e" ;; esac
	[ -f "$appdir/${e#\$APPDIR/}" ] || die "$cfg: class path entry missing: $e"
	n=$((n + 1))
done
printf '%s\n' "$lines" | grep -qx 'java-options=-Dunbbayes.home=\$APPDIR' ||
	die "$cfg: no java-options=-Dunbbayes.home=\$APPDIR"
echo "check-launcher.sh: $cfg: main class $main, $n class path entries, all present"

# 2. the launcher
launcher=$(find "$app_root" \( -path '*/Contents/MacOS/UnBBayes' -o -path '*/bin/UnBBayes' -o -name UnBBayes.exe \) \
	-type f | head -n 1)
[ -n "$launcher" ] || die "no launcher (Contents/MacOS/UnBBayes, bin/UnBBayes or UnBBayes.exe) in $app_root"
out=$(mktemp -d)/asia.txt
echo "check-launcher.sh: $launcher -n asia.net -o $out"
# JAVA_TOOL_OPTIONS: read by the JVM the launcher starts, so headless without changing the launcher's options
status=0
JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-}${JAVA_TOOL_OPTIONS:+ }-Djava.awt.headless=true" \
	"$launcher" -n "$(native "$net")" -o "$(native "$out")" || status=$?
[ $status -eq 0 ] || die "the launcher exited with $status"
[ -s "$out" ] || die "the launcher wrote no marginals to $out"
tr -d '\r' < "$out" | grep -q '^L=0\.055,' || die "no L=0.055 in the launcher's marginals: $(tr -d '\r' < "$out" | head -n 10)"
echo "check-launcher.sh: OK ($(tr -d '\r' < "$out" | grep '^L='))"
