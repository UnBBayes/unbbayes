#!/usr/bin/env bash
# Tests of check-published-pom.sh on small POMs (#1482). Run from anywhere; needs only python3.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fails=0
expect() { # pass|fail, pom file, label
  local want=$1 pom=$2 label=$3 got
  if "$here/check-published-pom.sh" "$pom" 4.49.0 >/dev/null 2>&1; then got=pass; else got=fail; fi
  if [ "$got" = "$want" ]; then echo "ok   $label"; else echo "FAIL $label (got $got, wanted $want)"; fails=1; fi
}
pom() { # file, dependencies XML
  printf '<project xmlns="http://maven.apache.org/POM/4.0.0"><groupId>org.unbbayes</groupId><artifactId>unbbayes.learning</artifactId><version>1.14.11</version><dependencies>%s</dependencies></project>\n' "$2" > "$work/$1"
}
core='<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>4.49.0</version></dependency>'
pom good.xml "$core<dependency><groupId>x</groupId><artifactId>y</artifactId><version>1.0</version><scope>runtime</scope></dependency>"
# the POM the release profile built before flatten (#1482): the core's tests jar at test scope, a SNAPSHOT
pom test-jar.xml "$core<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>4.49.0-SNAPSHOT</version><type>test-jar</type><scope>test</scope></dependency>"
pom test-scope.xml "$core<dependency><groupId>junit</groupId><artifactId>junit</artifactId><version>4.13.2</version><scope>test</scope></dependency>"
pom snapshot-core.xml '<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>4.50.0-SNAPSHOT</version></dependency>'
pom other-core.xml '<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>4.48.0</version></dependency>'
pom property-core.xml '<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>${unbbayes.core.release}</version></dependency>'
pom no-core.xml ''
echo 'not xml' > "$work/bad.xml"
expect pass "$work/good.xml" "released core and a runtime dependency pass"
expect fail "$work/test-jar.xml" "the core's SNAPSHOT tests jar at test scope is refused"
expect fail "$work/test-scope.xml" "any test-scope dependency is refused, even a released one"
expect fail "$work/snapshot-core.xml" "a SNAPSHOT core is refused"
expect fail "$work/other-core.xml" "a different released core is refused"
expect fail "$work/property-core.xml" "an unresolved \${property} core version is refused"
expect fail "$work/no-core.xml" "a POM with no core dependency is refused"
expect fail "$work/bad.xml" "a file that is not XML is refused"
exit $fails
