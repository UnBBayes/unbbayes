#!/usr/bin/env bash
# Tests of pom-version.sh on small pom.xml files (#1639). Run from anywhere; needs only python3.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fails=0
expect() { # expected output ("" = must fail), pom file, label, [property]
  local want=$1 pom=$2 label=$3 prop=${4:-} got
  if got=$("$here/pom-version.sh" "$pom" $prop 2>/dev/null); then :; else got=""; fi
  if [ "$got" = "$want" ]; then echo "ok   $label"; else echo "FAIL $label (got '$got', wanted '$want')"; fails=1; fi
}
cat > "$work/own.xml" <<'X'
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <parent><groupId>g</groupId><artifactId>p</artifactId><version>9.9.9</version></parent>
  <groupId>g</groupId><artifactId>a</artifactId><version>4.49.0</version>
  <dependencies><dependency><groupId>x</groupId><artifactId>y</artifactId><version>1.0</version></dependency></dependencies>
</project>
X
cat > "$work/parent-only.xml" <<'X'
<project><parent><groupId>g</groupId><artifactId>p</artifactId><version>2.0.1</version></parent><artifactId>a</artifactId></project>
X
cat > "$work/property.xml" <<'X'
<project><groupId>g</groupId><artifactId>a</artifactId><version>${revision}</version></project>
X
echo '<project><artifactId>a</artifactId></project>' > "$work/none.xml"
echo 'not xml' > "$work/bad.xml"
expect 4.49.0 "$work/own.xml" "the project's own version, not the parent's or a dependency's"
expect 2.0.1 "$work/parent-only.xml" "the parent's version when the project has none"
expect "" "$work/property.xml" "a \${property} version is refused"
expect "" "$work/none.xml" "no version at all is refused"
expect "" "$work/bad.xml" "a file that is not XML is refused"
expect "" "$work/missing.xml" "a missing file is refused"
cat > "$work/props.xml" <<'X'
<project><version>1.0.0</version><properties><other>x</other><unbbayes.version>4.49.0-SNAPSHOT</unbbayes.version><ref>${unbbayes.version}</ref></properties></project>
X
expect 4.49.0-SNAPSHOT "$work/props.xml" "a property of <properties>, not the project version" unbbayes.version
expect "" "$work/props.xml" "a property that is itself a \${reference} is refused" ref
expect "" "$work/props.xml" "an absent property is refused" nope
mcp=$("$here/pom-version.sh" "$here/../../../mcp/pom.xml" unbbayes.version)
case "$mcp" in [0-9]*.[0-9]*.[0-9]*) echo "ok   mcp/pom.xml unbbayes.version reads as $mcp";; *) echo "FAIL mcp pom: '$mcp'"; fails=1;; esac
real=$("$here/pom-version.sh" "$here/../../../pom.xml")
case "$real" in [0-9]*.[0-9]*.[0-9]*) echo "ok   the repository's pom.xml reads as $real";; *) echo "FAIL repository pom: '$real'"; fails=1;; esac
exit "$fails"
