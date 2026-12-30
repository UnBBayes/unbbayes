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
#   tools/release/desktop/package.sh disk-image <macos platform> <app folder>
#       target/desktop-release/unbbayes-<version>-<platform>.dmg from the UnBBayes.app that app-image left in <app folder>
#       (#3903, design: docs/design/mac-disk-image.md): a double click opens a window with the app, an arrow and the
#       Applications folder. jpackage arranges that window by driving the Finder, which opens windows for some seconds, so
#       this runs on GitHub's runners only and is refused elsewhere. It goes on without a word when the Finder step fails, and
#       then the link to Applications is missing: always run disk_image.py check on the result.
#
#   tools/release/desktop/package.sh archive <folder>
#       zips <folder> into <folder>.zip (zip, or 7z where zip is missing, as on the Windows runners); app-image
#       uses it for its output, and test_package.py checks both ways.
#
#   tools/release/desktop/package.sh check-jdk
#       prints the JDK this script would use and its version, and fails if it is not Java 21.
#
# Release build (the default): the runtime comes from the pinned Temurin archive of tools/release/mcp/jdks.txt for
# <platform>. The script downloads it with fetch-jdk.sh, which checks the archive's SHA-256 against the pin and
# refuses a mismatch, and runs jlink and jpackage from that JDK. A JDK from the PATH or JAVA_HOME is never used,
# and a <target JDK> argument is refused. For a local try, ALLOW_UNPINNED_JDK=1 uses the JDK of JAVA_HOME or the PATH
# (or <target JDK>) instead, after checking its version against the pin; a release build never sets it.
#
# Before it: build the plug-ins with tools/release/desktop/build-plugins.sh, and build the core and its dist with `mvn -DskipTests package assembly:single` at the repository root;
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
#   PLUGINS_DIR       the folder of built plug-ins (default: target/desktop-plugins, made by build-plugins.sh):
#                     one folder per plug-in, and folders.tsv. Every supported plug-in of
#                     tools/release/announce/plugins.tsv (the verified list of #916) must be there, or the build fails
#   OUT               output folder (default: target/desktop-release at the repository root)
set -eu

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
OUT=${OUT:-"$ROOT/target/desktop-release"}
# the pinned Temurin table
JDKS=${JDKS_FILE:-"$ROOT/tools/release/mcp/jdks.txt"}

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

# Prints "<os> <arch>" of jdks.txt for the platform name $1.
jdk_row() {
	case "$1" in
	macos-aarch64) echo "mac aarch64" ;;
	macos-x64) echo "mac x64" ;;
	linux-x64) echo "linux x64" ;;
	windows-x64) echo "windows x64" ;;
	*) die "unknown platform $1 (macos-aarch64, macos-x64, linux-x64, windows-x64)" ;;
	esac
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
	err="$OUT/jdeps-errors.txt"
	# the jars of lib/ one by one: jdeps on Windows does not expand a "lib/*" class path (InvalidPathException:
	# Illegal char <*>, #1783). There the list takes Windows paths and ";" (Git Bash's cygpath), elsewhere ":".
	cp="" sep=":" main=$2
	command -v cygpath >/dev/null 2>&1 && { sep=";"; main=$(cygpath -w "$2"); }
	for j in "$1"/lib/*.jar; do
		[ -f "$j" ] || continue
		command -v cygpath >/dev/null 2>&1 && j=$(cygpath -w "$j")
		cp="$cp${cp:+$sep}$j"
	done
	found=$("$(tool jdeps)" --multi-release 21 --ignore-missing-deps --print-module-deps \
		--class-path "$cp" "$main" 2>"$err" | tail -n 1 | tr -d '\r')
	case "$found" in
	java.base*) rm -f "$err" ;;
	*) die "jdeps did not print a module list (got: $found); jdeps said: $(head -n 20 "$err")" ;;
	esac
	echo "$found,$EXTRA_MODULES" | tr , "\n" | awk '!seen[$0]++' | paste -sd, -
}

# Fails unless the JDK $1 is the Temurin release pinned in tools/release/mcp/jdks.txt (jlink needs the host JDK
# and the target's jmods at exactly one version, and the pin is the reviewed trust root). The pinned release
# is in the download URL: .../jdk-21.0.13.1%2B2/... gives 21.0.13.1. Used for local tries only; a release build
# fetches the pinned archive and checks its SHA-256 instead.
check_pin() {
	pinned=$(sed -n 's#.*jdk-\([0-9.]*\)%2B.*#\1#p' "$JDKS" | sort -u)
	[ "$(echo "$pinned" | wc -l)" -eq 1 ] && [ -n "$pinned" ] || die "jdks.txt does not pin exactly one JDK release"
	rel=""
	for f in "$1/release" "$1/Contents/Home/release"; do [ -f "$f" ] && rel=$f; done
	[ -n "$rel" ] || die "no release file in $1: cannot check it against the pin $pinned"
	have=$(sed -n 's/^JAVA_VERSION="\(.*\)"/\1/p' "$rel")
	[ "$have" = "$pinned" ] || die "JDK $1 is $have, jdks.txt pins $pinned (ALLOW_UNPINNED_JDK=1 for a local try)"
}

# Zips the folder $1 into $1.zip, with the folder as the zip's top entry. zip keeps the macOS app's symbolic links
# (-y); the Windows runners have 7z but no zip (#1279), so 7z is used when zip is missing (#1783).
archive() {
	[ -d "$1" ] || die "archive: no folder $1"
	parent=$(dirname "$1")
	base=$(basename "$1")
	rm -f "$1.zip"
	if command -v zip >/dev/null 2>&1; then
		(cd "$parent" && zip -q -r -y "$base.zip" "$base")
	elif command -v 7z >/dev/null 2>&1; then
		(cd "$parent" && 7z a -tzip -bd "$base.zip" "$base" >/dev/null)
	else
		die "neither zip nor 7z found"
	fi
}

# Sets JAVA_HOME and PATH to the pinned JDK for platform $1 (its row in jdks.txt), fetched into the folder $2, and jdk to its
# folder. fetch-jdk.sh checks its SHA-256; a JDK from the PATH is never used.
use_pinned_jdk() {
	row=$(jdk_row "$1")
	# shellcheck disable=SC2086
	jdk=$(JDKS_FILE="$JDKS" "$ROOT/tools/release/mcp/fetch-jdk.sh" $row "$2") || die "could not fetch the pinned JDK for $1"
	case "$jdk" in
	"$2"/*) ;;
	*) die "fetch-jdk.sh printed $jdk, outside $2" ;;
	esac
	JAVA_HOME=$jdk
	[ -d "$jdk/Contents/Home" ] && JAVA_HOME=$jdk/Contents/Home
	export JAVA_HOME
	PATH="$JAVA_HOME/bin:$PATH"
	export PATH
}

make_disk_image() {
	[ $# -eq 2 ] || die "usage: package.sh disk-image <macos platform> <app folder>"
	case "$1" in macos-*) ;; *) die "disk-image: only for macos-aarch64 and macos-x64, not $1" ;; esac
	[ -d "$2/UnBBayes.app" ] || die "disk-image: no UnBBayes.app in $2: run package.sh app-image $1 first"
	[ "${GITHUB_ACTIONS:-}" = true ] ||
		die "disk-image: jpackage would open Finder windows on this Mac: build it on GitHub's runners (desktop-packages.yml)"
	work="$OUT/work-dmg-$1"
	rm -rf "$work"
	mkdir -p "$work/jdk" "$work/dmg"
	use_pinned_jdk "$1" "$work/jdk"
	ver=$(version)
	dmg="$OUT/unbbayes-$ver-$1.dmg"
	# --resource-dir: the picture of the window and the icon of the disk image, which jpackage finds by the app's name
	"$(tool jpackage)" --type dmg --name UnBBayes --app-version "$(app_version "$ver")" --vendor UnBBayes \
		--app-image "$2/UnBBayes.app" --resource-dir "$HERE/icons/mac-window" --dest "$work/dmg" --verbose
	mv "$work/dmg"/UnBBayes-*.dmg "$dmg"
	rm -rf "$work"
	echo "package.sh: wrote $dmg ($(wc -c < "$dmg" | awk '{ printf "%.1f MiB", $1 / 1048576 }'))"
}

make_image() {
	[ $# -ge 1 ] || die "usage: package.sh app-image <platform> [<target JDK>]"
	platform=$1
	jdk_row "$platform" >/dev/null
	work="$OUT/work-$platform"
	if [ "${ALLOW_UNPINNED_JDK:-0}" = 1 ]; then
		# local try: the JDK of JAVA_HOME or the PATH, or the one given; only its version is checked
		jdk=${2:-$(dirname "$(dirname "$(tool jlink)")")}
		check_pin "$jdk"
	else
		[ $# -lt 2 ] || die "a <target JDK> is only for local tries (ALLOW_UNPINNED_JDK=1): a release build uses the pinned archive"
		# release build: the pinned archive, its SHA-256 checked by fetch-jdk.sh, never a JDK from the PATH
		rm -rf "$work"
		mkdir -p "$work/jdk"
		use_pinned_jdk "$platform" "$work/jdk"
	fi
	jlink=$(tool jlink)
	jpackage=$(tool jpackage)
	ver=$(version)
	name="unbbayes-$ver-$platform"
	zip_in=${DIST_ZIP:-"$ROOT/target/unbbayes-$ver-dist.zip"}
	[ -f "$zip_in" ] || die "no $zip_in: build it first with mvn -DskipTests package assembly:single at the repository root"
	command -v zip >/dev/null 2>&1 || command -v 7z >/dev/null 2>&1 || die "zip not found"

	mkdir -p "$work/in" "$work/image"
	# the dist zip has one top folder: its content is what the app carries. unzip-any.sh, because the Windows
	# runners have 7z but no unzip (#1279, #1783)
	"$ROOT/tools/ci/unzip-any.sh" "$zip_in" "$work/unzipped"
	top=$(find "$work/unzipped" -mindepth 1 -maxdepth 1 -type d | head -n 1)
	[ -n "$top" ] || die "$zip_in has no top folder"
	cp -R "$top"/. "$work/in/"
	jar=$(ls "$work/in"/unbbayes-*.jar 2>/dev/null | grep -v -e '-sources' -e '-javadoc' -e '-tests' | head -n 1)
	[ -n "$jar" ] || die "no unbbayes-<version>.jar in $zip_in"
	jarname=$(basename "$jar")
	# the classic launchers do not belong in an app that has its own
	rm -f "$work/in/unbbayes.sh" "$work/in/unbbayes.bat"
	# the plug-ins: every folder of the supported plug-ins' ZIPs (#916's list, #2974), or the build fails
	plugins=${PLUGINS_DIR:-"$ROOT/target/desktop-plugins"}
	[ -d "$plugins" ] || die "no plug-ins folder $plugins: run tools/release/desktop/build-plugins.sh first"
	mkdir -p "$work/in/plugins"
	python3 "$HERE/plugins.py" install "$plugins" "$work/in/plugins" || die "could not add the plug-ins"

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
	opts="$opts --java-options --add-exports=java.xml/com.sun.org.apache.xml.internal.serialize=ALL-UNNAMED"
	opts="$opts --java-options --enable-native-access=ALL-UNNAMED" # FlatLaf's native library (#3123)
	case "$platform" in
	macos-*) opts="$opts --java-options --add-exports=java.desktop/com.apple.eawt.event=ALL-UNNAMED" ;;
	esac
	# UnBBayes' own icon; without --icon, jpackage gives the app the Java mascot (#2904). Made by icons.py.
	case "$platform" in
	macos-*) icon="$HERE/icons/UnBBayes.icns" ;;
	windows-*) icon="$HERE/icons/UnBBayes.ico" ;;
	*) icon="$HERE/icons/UnBBayes.png" ;;
	esac
	# shellcheck disable=SC2086
	"$jpackage" --type app-image --name UnBBayes --app-version "$(app_version "$ver")" \
		--vendor UnBBayes --description "UnBBayes: Bayesian networks" --icon "$icon" \
		--input "$work/in" --main-jar "$jarname" --main-class unbbayes.Main \
		--runtime-image "$work/runtime" $opts --dest "$work/image"

	# the zip's top folder carries the version and platform; the app image is inside it
	rm -rf "$OUT/$name"
	mkdir -p "$OUT/$name"
	cp -R "$work/image"/. "$OUT/$name/"
	cp "$ROOT/LICENSE.txt" "$OUT/$name/LICENSE.txt"
	cp "$HERE/README.txt" "$OUT/$name/README.txt"
	archive "$OUT/$name"
	rm -rf "$work"
	# the file's size in MiB (wc -c), not du's disk usage, which rounds up to blocks
	echo "package.sh: wrote $OUT/$name.zip ($(wc -c < "$OUT/$name.zip" | awk '{ printf "%.1f MiB", $1 / 1048576 }'))"
}

case "${1:-}" in
app-image) shift; mkdir -p "$OUT"; make_image "$@" ;;
disk-image) shift; mkdir -p "$OUT"; make_disk_image "$@" ;;
archive) shift; [ $# -eq 1 ] || die "usage: package.sh archive <folder>"; archive "$1" ;;
check-jdk)
	jlink=$(tool jlink)
	echo "$(dirname "$(dirname "$jlink")")"
	# Java prints "Picked up JAVA_TOOL_OPTIONS: ..." or "NOTE: Picked up JDK_JAVA_OPTIONS: ..." before its version when that variable is set
	java_version=$("$(tool java)" -version 2>&1 | grep -vE '^(NOTE: )?Picked up ' | head -n 1)
	echo "$java_version"
	echo "$java_version" | grep -q '"21' || die "Java 21 needed"
	;;
*) die "usage: package.sh app-image <platform> [<target JDK>] | disk-image <macos platform> <app folder> | archive <folder> | check-jdk" ;;
esac
