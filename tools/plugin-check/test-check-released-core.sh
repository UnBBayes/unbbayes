#!/usr/bin/env bash
# Tests check-released-core.sh and LinkCheck.java (#2335) on a small made-up core and plug-ins. No network: the
# "releases" are files. Needs a JDK. Run: tools/plugin-check/test-check-released-core.sh
set -eu
HERE="$(cd "$(dirname "$0")" && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
mkdir -p "$T/repo/tools/plugin-check" "$T/repo/target" "$T/repo/modules"
cp "$HERE/check-released-core.sh" "$HERE/LinkCheck.java" "$T/repo/tools/plugin-check/"
CHECK="$T/repo/tools/plugin-check/check-released-core.sh"
export RELEASES_URL="file://$T/releases"
unset GITHUB_REF GITHUB_BASE_REF
# many short JVM runs: the quick compiler is enough, and LinkCheck is compiled once
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -XX:TieredStopAtLevel=1 -XX:+UseSerialGC"
export LINK_CHECK_CLASSES="$T/link-check"
javac -nowarn -d "$LINK_CHECK_CLASSES" "$HERE/LinkCheck.java"
failures=0
sha256() { if command -v sha256sum > /dev/null; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d ' ' -f 1; }

# pack <file> <folder>: zips the folder's content; zip where there is one, as jar starts a JVM each time
pack() { if command -v zip > /dev/null; then (cd "$2" && zip -qr "$1" .); else jar cfM "$1" -C "$2" .; fi; }
# source <folder> <class> <text>
source_file() { mkdir -p "$T/$1/$(dirname "$2")"; echo "package $(dirname "$2" | tr / .); $3" > "$T/$1/$2.java"; }
# compile <folder> <class path>: its sources into <folder>.jar
compile() {
	mkdir -p "$T/$1.classes"
	find "$T/$1" -name '*.java' > "$T/$1.txt"
	javac -nowarn -d "$T/$1.classes" -cp "$2" @"$T/$1.txt"
	pack "$T/$1.jar" "$T/$1.classes"
}
# core <version> <jar>: a release with that core
core() {
	local d="$T/core-$1/unbbayes-$1" r="$T/releases/download/v$1"
	mkdir -p "$d/lib" "$d/plugins/unbbayes.core" "$r"
	cp "$2" "$d/unbbayes.jar"
	echo '<plugin id="unbbayes.util.extension.core" version="1"/>' > "$d/plugins/unbbayes.core/plugin.xml"
	pack "$r/unbbayes-$1.zip" "$T/core-$1"
	echo "$(sha256 "$r/unbbayes-$1.zip")  unbbayes-$1.zip" > "$r/SHA256SUMS.txt"
}
# plugin <id> <version> <descriptor text> [<jar> <name in the folder>]...: makes <id>-<version>-dist.zip
plugin() {
	local id="$1" version="$2" xml="$3" d="$T/$1-$2/$1-$2"; shift 3
	mkdir -p "$d/lib"
	echo "<plugin id=\"$id\" version=\"$version\">$xml</plugin>" > "$d/plugin.xml"
	while [ $# -gt 0 ]; do cp "$T/$1" "$d/$2"; shift 2; done
	pack "$T/$id-$version-dist.zip" "$T/$id-$version"
}
lib() { echo "<library id=\"$1\" path=\"$1\" type=\"code\"/>"; }
CORE='<import plugin-id="unbbayes.util.extension.core"/>'

# check <name> <expected exit> <expected text> <arguments...>
check() {
	local name="$1" want="$2" text="$3" out status=0; shift 3
	out="$("$CHECK" "$@" 2>&1)" || status=$?
	if [ "$status" -ne "$want" ] || ! grep -qF -- "$text" <<< "$out"; then
		echo "FAIL $name: exit $status (expected $want), expected text: $text"; sed 's/^/   /' <<< "$out"; failures=$((failures + 1))
	else
		echo "ok   $name"
	fi
}

# the core of main has more than the released one: a class, a method, a field and a library
source_file released unbbayes/Main "public class Main { public void old() {} }"
source_file released unbbayes/Sub "public class Sub extends Main { }"
compile released "$T"
source_file main unbbayes/Main "public class Main { public void old() {} public void added() {} public int count; }"
source_file main unbbayes/Sub "public class Sub extends Main { }"
source_file main unbbayes/New "public class New { }"
compile main "$T"
source_file library org/log/Logger "public class Logger { public static void log() {} }"
compile library "$T"
core 1.0 "$T/released.jar"
core 2.0 "$T/main.jar"

CP="$T/main.jar:$T/library.jar"
source_file good p/Good "public class Good { void f(int[] a) { new unbbayes.Sub().old(); a.clone(); Runnable r = () -> System.out.println(1 + \"x\" + a); } }"
source_file cls p/Uses "public class Uses { Object f() { return new unbbayes.New(); } }"
source_file method p/Uses "public class Uses { void f() { new unbbayes.Sub().added(); } }"
source_file field p/Uses "public class Uses { int f() { return new unbbayes.Main().count; } }"
source_file logs p/Logs "public class Logs { void f() { org.log.Logger.log(); } }"
for p in good cls method field logs; do compile $p "$CP" & done; wait
source_file user q/User "public class User extends p.Good { }"
compile user "$T/good.jar:$CP"

plugin good 1.0 "$CORE$(lib good.jar)" good.jar good.jar
for p in cls method field; do plugin $p 1.0 "$CORE$(lib $p.jar)" $p.jar $p.jar; done
plugin logs 1.0 "$CORE$(lib logs.jar)" logs.jar logs.jar
plugin logs 1.1 "$CORE$(lib logs.jar)" logs.jar logs.jar library.jar lib/library.jar
plugin logs 1.2 "$CORE$(lib logs.jar)$(lib lib/library.jar)" logs.jar logs.jar library.jar lib/library.jar
plugin user 1.0 "$CORE<import plugin-id=\"good\"/>$(lib user.jar)" user.jar user.jar
mkdir "$T/program"; echo x > "$T/program/readme.txt"; pack "$T/program.zip" "$T/program"

R="$T/releases/download/v1.0/unbbayes-1.0.zip"
check "a plug-in that links (inherited method, array, lambda)" 0 "1 of 1 plug-ins link" "$R" "$T/good-1.0-dist.zip"
check "a class only main has" 1 "no class unbbayes.New, used by p.Uses" "$R" "$T/cls-1.0-dist.zip"
check "a method only main has" 1 "no method unbbayes.Sub.added()V, used by p.Uses" "$R" "$T/method-1.0-dist.zip"
check "a field only main has" 1 "no field unbbayes.Main.count I, used by p.Uses" "$R" "$T/field-1.0-dist.zip"
check "the same three link on main's core" 0 "3 of 3 plug-ins link" 2.0 "$T/cls-1.0-dist.zip" "$T/method-1.0-dist.zip" "$T/field-1.0-dist.zip"
check "a library that is not there (#2334)" 1 "no class org.log.Logger, used by p.Logs" "$R" "$T/logs-1.0-dist.zip"
check "a library that plugin.xml does not declare" 1 "no class org.log.Logger" "$R" "$T/logs-1.1-dist.zip"
check "a declared library" 0 "1 of 1" "$R" "$T/logs-1.2-dist.zip"
check "an imported plug-in that is not given" 1 "no plug-in good among the ZIPs" "$R" "$T/user-1.0-dist.zip"
check "an imported plug-in" 0 "1 of 1" "$R" "$T/user-1.0-dist.zip" --imports "$T/good-1.0-dist.zip" "$T/cls-1.0-dist.zip"
check "a ZIP that is not a plug-in" 0 "SKIP program.zip" "$R" "$T/good-1.0-dist.zip" "$T/program.zip"
check "nothing but such a ZIP" 2 "0 of 0" "$R" "$T/program.zip"
check "not a core" 2 "no UnBBayes core in" "$T/program.zip" "$T/good-1.0-dist.zip"

# the download
check "a version's core is downloaded" 0 "1 of 1" 1.0 "$T/good-1.0-dist.zip"
check "a version without a release" 2 "no unbbayes-9.0.zip on the release v9.0" 9.0 "$T/good-1.0-dist.zip"
core 3.0 "$T/main.jar"; echo x >> "$T/releases/download/v3.0/unbbayes-3.0.zip"
check "a core with another SHA-256" 2 "is not the file its SHA256SUMS.txt names" 3.0 "$T/good-1.0-dist.zip"

# --release-branch: module good targets 1.0; its ZIP and cls's are final, method's is a snapshot
module() { # <name> <zip> <released core>
	mkdir -p "$T/repo/modules/$1/target"; cp "$T/$2" "$T/repo/modules/$1/target/${4:-$2}"
	echo "<project>
<parent>
<version>7</version>
</parent>
<unbbayes.core.release>$3</unbbayes.core.release>
</project>" > "$T/repo/modules/$1/pom.xml"
}
echo "<project>
<version>4.0-SNAPSHOT</version>
</project>" > "$T/repo/pom.xml"
printf '<module>%s</module>\n' good method > "$T/repo/modules/pom.xml"
module method method-1.0-dist.zip 1.0 method-1.0-SNAPSHOT-dist.zip
check "release branch, no final version" 0 "nothing to check" --release-branch
module good good-1.0-dist.zip 1.0
check "release branch, a snapshot is not checked" 0 "1 of 1" --release-branch
printf '<module>%s</module>\n' good method cls > "$T/repo/modules/pom.xml"
module cls cls-1.0-dist.zip 1.0
check "release branch, a final plug-in that needs main's core" 1 "no class unbbayes.New" --release-branch
module cls cls-1.0-dist.zip 2.0
check "release branch, each against the core it targets" 0 "target: 2.0" --release-branch
module cls cls-1.0-dist.zip 1.0
echo "<project>
<version>4.0</version>
</project>" > "$T/repo/pom.xml"
cp "$T/releases/download/v2.0/unbbayes-2.0.zip" "$T/repo/target/unbbayes-4.0-dist.zip"
check "core release branch, the core just built" 0 "2 of 2" --release-branch

if [ "$failures" -gt 0 ]; then echo "$failures failed"; exit 1; fi
echo "all passed"
