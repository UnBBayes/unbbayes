#!/bin/sh
# Packs the UnBBayes MCP server for people who don't have Maven (issue #739, design #730 §6.6).
#
#   tools/release/mcp/package.sh zip
#       target/mcp-release/unbbayes-mcp-<version>.zip: the jar, lib/ (with the published UnBBayes
#       Learning plug-in, #1008), the launchers and README.txt. Needs Java 17 or later on the user's machine (the launcher finds it).
#
#   tools/release/mcp/package.sh jlink <platform> [<target JDK>]
#       target/mcp-release/unbbayes-mcp-<version>-<platform>.zip: the same, plus runtime/, a
#       Java runtime trimmed with jlink to the modules the server needs, so no Java install is
#       needed. <platform> is a name for the file (macos-aarch64, macos-x64, linux-x64,
#       windows-x64). <target JDK> is a JDK for that platform (a folder with jmods/, or a macOS
#       JDK with Contents/Home/jmods); it defaults to the JDK that runs jlink, which builds for
#       this machine. jlink can build a runtime for another platform from that platform's jmods,
#       but only when both JDKs have exactly the same version.
#
# Before either: build the server (mvn -DskipTests install at the root, then mvn package in
# mcp/). jlink and jdeps come from JAVA_HOME, or from the PATH. Needs zip, and curl and unzip for
# the Learning plug-in (add-learning.sh).
#
# Environment:
#   UNBBAYES_MCP_VERSION  version in the file names (default: the version in mcp/pom.xml)
#   OUT                   output folder (default: target/mcp-release at the repository root)
set -eu

HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../.." && pwd)
MCP="$ROOT/mcp"
TARGET="$MCP/target"
OUT=${OUT:-"$ROOT/target/mcp-release"}

# Modules the server needs beyond what jdeps finds in the jar and lib/ (see modules() below):
#   jdk.localedata    number and date formats for the Portuguese locale (--include-locales en,pt);
#                     java.base alone has only English
# Charsets: the core reads UTF-8, ISO-8859-1 and windows-1252 (DneIO), all in java.base. Add a
# module here only with the feature that needs it. jdk.httpserver (--http, #725) needs no entry:
# HttpTransport imports com.sun.net.httpserver, so jdeps finds it.
# java.instrument: so a Java agent in JAVA_TOOL_OPTIONS (APM, corporate tools) can load in the bundled runtime (#1597)
EXTRA_MODULES="jdk.localedata,java.instrument"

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
		die "$1 not found: set JAVA_HOME to a JDK 17 or later"
	fi
}

version() {
	if [ -n "${UNBBAYES_MCP_VERSION:-}" ]; then
		echo "$UNBBAYES_MCP_VERSION"
	else
		# the project's own <version>, the first one in the pom
		sed -n 's:.*<version>\(.*\)</version>.*:\1:p' "$MCP/pom.xml" | head -n 1
	fi
}

# Copies the server and the launchers into the folder $1.
stage() {
	[ -f "$TARGET/unbbayes-mcp.jar" ] && [ -d "$TARGET/lib" ] ||
		die "build the server first: mvn -DskipTests install, then mvn package in $MCP"
	rm -rf "$1"
	mkdir -p "$1"
	cp "$TARGET/unbbayes-mcp.jar" "$1/"
	cp -R "$TARGET/lib" "$1/lib"
	# the core looks for plug-ins in lib/plugins next to the jar and warns on every start when the folder
	# is missing; the server loads none. The folder holds a note, not nothing: an empty folder does not
	# survive every zip tool (the .mcpb lost it, #1541)
	mkdir -p "$1/lib/plugins"
	cp "$HERE/plugins-README.txt" "$1/lib/plugins/README.txt"
	cp "$MCP/extension/server/unbbayes-mcp" "$MCP/extension/server/unbbayes-mcp.cmd" "$1/"
	chmod 755 "$1/unbbayes-mcp"
	learning=$("$HERE/add-learning.sh" "$1/lib")
	sed "s/@LEARNING_VERSION@/$learning/" "$HERE/README.txt" > "$1/README.txt"
	cp "$ROOT/LICENSE.txt" "$1/LICENSE.txt"
}

# Zips the folder $1 (inside $OUT) into $OUT/$1.zip, keeping the unix permissions.
pack() {
	command -v zip >/dev/null 2>&1 || die "zip not found"
	rm -f "$OUT/$1.zip"
	(cd "$OUT" && zip -q -r "$1.zip" "$1")
	echo "package.sh: wrote $OUT/$1.zip ($(du -h "$OUT/$1.zip" | cut -f 1))"
}

# Prints the modules for jlink: what jdeps finds the jar and the lib folder $1 need, plus EXTRA_MODULES. The Learning
# plug-in is named too: nothing in the server's code refers to it, so jdeps would not look inside it.
modules() {
	found=$("$(tool jdeps)" --multi-release 17 --ignore-missing-deps --print-module-deps \
		--class-path "$1/*" "$TARGET/unbbayes-mcp.jar" "$1/unbbayes.learning.jar" 2>/dev/null | tail -n 1)
	case "$found" in
	java.base*) ;;
	*) die "jdeps did not print a module list (got: $found)" ;;
	esac
	echo "$found,$EXTRA_MODULES"
}

# Prints the jmods folder of the JDK $1.
jmods() {
	for dir in "$1/jmods" "$1/Contents/Home/jmods"; do
		[ -f "$dir/java.base.jmod" ] && { echo "$dir"; return; }
	done
	die "no jmods/java.base.jmod in $1 (jlink needs a JDK, not a JRE)"
}

make_zip() {
	name="unbbayes-mcp-$(version)"
	stage "$OUT/$name"
	pack "$name"
}

make_jlink() {
	[ $# -ge 1 ] || die "usage: package.sh jlink <platform> [<target JDK>]"
	platform=$1
	jlink=$(tool jlink)
	jdk=${2:-$(dirname "$(dirname "$jlink")")}
	name="unbbayes-mcp-$(version)-$platform"
	stage "$OUT/$name"
	mods=$(modules "$OUT/$name/lib")
	echo "package.sh: jlink $platform from $jdk with $mods"
	"$jlink" --module-path "$(jmods "$jdk")" --add-modules "$mods" \
		--include-locales en,pt \
		--strip-debug --no-man-pages --no-header-files --compress zip-6 \
		--output "$OUT/$name/runtime"
	pack "$name"
}

mkdir -p "$OUT"
case "${1:-}" in
zip) make_zip ;;
jlink) shift; make_jlink "$@" ;;
*) die "usage: package.sh zip | package.sh jlink <platform> [<target JDK>]" ;;
esac
