#!/bin/sh
# Builds the zero-install desktop app: UnBBayes with its own Java, no Java to install (issue #1781,
# milestone M3 of the docs-infra strategy; design: the MCP bundle, tools/release/mcp/package.sh).
#
#   tools/release/desktop/package.sh app-image <platform> [<target JDK>]
#       target/desktop-release/unbbayes-<version>-<platform>.zip. Unzip it and run the app inside:
#       UnBBayes.app on macOS, UnBBayes/bin/UnBBayes on Linux, UnBBayes\UnBBayes.exe on Windows.
#       The folder holds the core jar, lib/, plugins/, examples/, a jlinked Java runtime and the
#       native launcher that jpackage writes. <platform> names the file (macos-aarch64, macos-x64,
#       linux-x64, windows-x64). <target JDK> is a JDK of that platform (a folder with jmods/, or a
#       macOS JDK with Contents/Home/jmods); it defaults to the JDK that runs this script. jpackage
#       builds only for the platform it runs on, so each platform is built on its own runner (#1783).
#
#   tools/release/desktop/package.sh check-jdk
#       prints the JDK this script would use and its version, and fails if it is not Java 21.
#
# Before it: build the core and its dist with `mvn -DskipTests package assembly:single` at the repository root;
# that makes target/unbbayes-<version>-dist.zip, the same zip the classic download is. This script
# unpacks that zip as the content of the app, so the classic zip and the app never differ in files.
#
# The runtime is the pinned Temurin of tools/release/mcp/jdks.txt (fetch-jdk.sh checks its SHA-256);
# pass that JDK as <target JDK> and run this script with the same JDK: jlink needs both at exactly
# the same version.
#
# Environment:
#   UNBBAYES_VERSION  version in the file names (default: the version in pom.xml, without -SNAPSHOT
#                     if UNBBAYES_RELEASE=1)
#   DIST_ZIP          the dist zip to use (default: target/unbbayes-<version>-dist.zip)
#   PLUGINS_DIR       a folder of extra plug-in folders (for example the verified plug-ins of #916)
#                     copied into the app's plugins/; none by default
#   OUT               output folder (default: target/desktop-release at the repository root)
set -eu

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
OUT=${OUT:-"$ROOT/target/desktop-release"}

# Modules the app needs beyond what jdeps finds in the jar and lib/ (reflection and service loading
# hide them from jdeps). A module is added only with the feature that needs it.
#   java.desktop, java.sql, java.naming, java.prefs, java.management: Swing GUI, JDBC-style data
#       access, settings, JMX used by libraries in lib/
#   jdk.unsupported: sun.misc.Unsafe, used by some libraries
#   jdk.localedata: Portuguese number and date formats (--include-locales en,pt)
#   jdk.crypto.ec: elliptic-curve key exchange; it is loaded as a security provider, so jdeps cannot see it,
#       and without it every HTTPS handshake fails (the gallery fetch and the Assistant need HTTPS)
#   java.instrument: so a Java agent in JAVA_TOOL_OPTIONS can load in the bundled runtime (#1597)
EXTRA_MODULES="java.desktop,java.sql,java.naming,java.prefs,java.management,java.logging,jdk.unsupported,jdk.localedata,jdk.crypto.ec,java.instrument"

die() {
	echo "package.sh: $*" >&2
	exit 1
}

# Prints the path of the JDK tool $1, from JAVA_HOME or the PATH.
tool() {
	if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/$1" ]; then
		echo "$JAVA_HOME/bin/$1"
	elif command -v "$1" >/dev/null 2>&1; then
		command -v "$1"
	else
		die "$1 not found: set JAVA_HOME to a JDK 21"
	fi
}

version() {
	if [ -n "${UNBBAYES_VERSION:-}" ]; then
		echo "$UNBBAYES_VERSION"
		return
	fi
	# the project's own <version>, the first one in the pom
	v=$(sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$ROOT/pom.xml" | head -n 1)
	if [ "${UNBBAYES_RELEASE:-0}" = 1 ]; then v=${v%-SNAPSHOT}; fi
	echo "$v"
}

# jpackage wants a numeric app version (1 to 3 integers, the first at least 1 on macOS): 4.49.0-SNAPSHOT
# becomes 4.49.0.
app_version() {
	echo "$1" | sed 's/[^0-9.].*$//'
}

# Prints the jmods folder of the JDK $1.
jmods() {
	for dir in "$1/jmods" "$1/Contents/Home/jmods"; do
		[ -f "$dir/java.base.jmod" ] && { echo "$dir"; return; }
	done
	die "no jmods/java.base.jmod in $1 (jlink needs a JDK, not a JRE)"
}

# Prints the modules for jlink: what jdeps finds the jar and lib/ need, plus EXTRA_MODULES.
modules() {
	found=$("$(tool jdeps)" --multi-release 21 --ignore-missing-deps --print-module-deps \
		--class-path "$1/lib/*" "$2" 2>/dev/null | tail -n 1)
	case "$found" in
	java.base*) ;;
	*) die "jdeps did not print a module list (got: $found)" ;;
	esac
	echo "$found,$EXTRA_MODULES" | tr , "\n" | awk '!seen[$0]++' | paste -sd, -
}

# Fails unless the JDK $1 is the Temurin release pinned in tools/release/mcp/jdks.txt (jlink needs the host JDK
# and the target's jmods at exactly one version, and the pin is the reviewed trust root). The pinned release
# is in the download URL: .../jdk-21.0.13.1%2B2/... gives 21.0.13.1. ALLOW_UNPINNED_JDK=1 skips the check
# for a local try; a release build never sets it.
check_pin() {
	[ "${ALLOW_UNPINNED_JDK:-0}" = 1 ] && { echo "package.sh: warning: JDK pin not checked" >&2; return; }
	pinned=$(sed -n 's#.*jdk-\([0-9.]*\)%2B.*#\1#p' "$ROOT/tools/release/mcp/jdks.txt" | sort -u)
	[ "$(echo "$pinned" | wc -l)" -eq 1 ] && [ -n "$pinned" ] || die "jdks.txt does not pin exactly one JDK release"
	rel=""
	for f in "$1/release" "$1/Contents/Home/release"; do [ -f "$f" ] && rel=$f; done
	[ -n "$rel" ] || die "no release file in $1: cannot check it against the pin $pinned"
	have=$(sed -n 's/^JAVA_VERSION="\(.*\)"/\1/p' "$rel")
	[ "$have" = "$pinned" ] || die "JDK $1 is $have, jdks.txt pins $pinned (ALLOW_UNPINNED_JDK=1 for a local try)"
}

make_image() {
	[ $# -ge 1 ] || die "usage: package.sh app-image <platform> [<target JDK>]"
	platform=$1
	jlink=$(tool jlink)
	jpackage=$(tool jpackage)
	jdk=${2:-$(dirname "$(dirname "$jlink")")}
	check_pin "$jdk"
	ver=$(version)
	name="unbbayes-$ver-$platform"
	zip_in=${DIST_ZIP:-"$ROOT/target/unbbayes-$ver-dist.zip"}
	[ -f "$zip_in" ] || die "no $zip_in: build it first with mvn -DskipTests package at the repository root"
	command -v zip >/dev/null 2>&1 || command -v 7z >/dev/null 2>&1 || die "zip not found"

	work="$OUT/work-$platform"
	rm -rf "$work"
	mkdir -p "$work/in" "$work/image"
	# the dist zip has one top folder: its content is what the app carries
	unzip -q "$zip_in" -d "$work/unzipped"
	top=$(find "$work/unzipped" -mindepth 1 -maxdepth 1 -type d | head -n 1)
	[ -n "$top" ] || die "$zip_in has no top folder"
	cp -R "$top"/. "$work/in/"
	jar=$(ls "$work/in"/unbbayes-*.jar 2>/dev/null | grep -v -e '-sources' -e '-javadoc' -e '-tests' | head -n 1)
	[ -n "$jar" ] || die "no unbbayes-<version>.jar in $zip_in"
	jarname=$(basename "$jar")
	# the classic launchers do not belong in an app that has its own
	rm -f "$work/in/unbbayes.sh" "$work/in/unbbayes.bat"
	if [ -n "${PLUGINS_DIR:-}" ]; then
		[ -d "$PLUGINS_DIR" ] || die "PLUGINS_DIR $PLUGINS_DIR is not a folder"
		mkdir -p "$work/in/plugins"
		cp -R "$PLUGINS_DIR"/. "$work/in/plugins/"
	fi

	mods=$(modules "$work/in" "$jar")
	echo "package.sh: jlink $platform from $jdk with $mods"
	"$jlink" --module-path "$(jmods "$jdk")" --add-modules "$mods" \
		--include-locales en,pt \
		--strip-debug --no-man-pages --no-header-files --compress zip-6 \
		--output "$work/runtime"

	# JVM options of the launcher: the launcher script's defaults (unbbayes.sh), with $APPDIR as the app's
	# folder. The manifest's Add-Exports and Add-Opens are only read by `java -jar`, so they are given here.
	opts="--java-options -Xms128M --java-options -Xmx1024M"
	opts="$opts --java-options -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer"
	opts="$opts --java-options -Dunbbayes.home=\$APPDIR"
	opts="$opts --java-options -Dlog4j2.configurationFile=\$APPDIR/log4j2.xml"
	opts="$opts --java-options --add-opens=java.base/java.security=ALL-UNNAMED"
	opts="$opts --java-options --add-opens=java.base/java.net=ALL-UNNAMED"
	case "$platform" in
	macos-*) opts="$opts --java-options --add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED" ;;
	esac
	# shellcheck disable=SC2086
	"$jpackage" --type app-image --name UnBBayes --app-version "$(app_version "$ver")" \
		--vendor UnBBayes --description "UnBBayes: Bayesian networks" \
		--input "$work/in" --main-jar "$jarname" --main-class unbbayes.Main \
		--runtime-image "$work/runtime" $opts --dest "$work/image"

	# the zip's top folder carries the version and platform; the app image is inside it
	rm -rf "$OUT/$name"
	mkdir -p "$OUT/$name"
	cp -R "$work/image"/. "$OUT/$name/"
	cp "$ROOT/LICENSE.txt" "$OUT/$name/LICENSE.txt"
	cp "$HERE/README.txt" "$OUT/$name/README.txt"
	rm -f "$OUT/$name.zip"
	(cd "$OUT" && zip -q -r -y "$name.zip" "$name")
	rm -rf "$work"
	echo "package.sh: wrote $OUT/$name.zip ($(du -h "$OUT/$name.zip" | cut -f 1))"
}

case "${1:-}" in
app-image) shift; mkdir -p "$OUT"; make_image "$@" ;;
check-jdk)
	jlink=$(tool jlink)
	echo "$(dirname "$(dirname "$jlink")")"
	"$(tool java)" -version 2>&1 | head -n 1
	"$(tool java)" -version 2>&1 | head -n 1 | grep -q '"21' || die "Java 21 needed"
	;;
*) die "usage: package.sh app-image <platform> [<target JDK>] | check-jdk" ;;
esac
