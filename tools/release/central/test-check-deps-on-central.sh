#!/usr/bin/env bash
# Tests of check-deps-on-central.sh on throwaway poms (#1657). Needs mvn and network (Central).
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/good" "$work/bad" "$work/testonly"
pom() { # dir, dependency xml
cat > "$1/pom.xml" <<POM
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>t</groupId><artifactId>t</artifactId><version>1</version>
  <dependencies>$2</dependencies>
  <repositories><repository><id>lib-repo</id><url>file:///no-such-repo-for-the-test</url></repository></repositories>
</project>
POM
}
pom "$work/good" "<dependency><groupId>commons-logging</groupId><artifactId>commons-logging</artifactId><version>1.2</version></dependency>"
pom "$work/bad" "<dependency><groupId>org.unbbayes.thirdparty</groupId><artifactId>no-such-artifact</artifactId><version>0.0.1-unpublished</version></dependency>"
# a test-scope dependency that is not on Central does not matter
pom "$work/testonly" "<dependency><groupId>org.unbbayes.thirdparty</groupId><artifactId>no-such-artifact</artifactId><version>0.0.1-unpublished</version><scope>test</scope></dependency>"

fails=0
expect() { # expected exit, dir, label
  local got=0
  "$here/check-deps-on-central.sh" "$2/pom.xml" >"$work/out" 2>&1 || got=$?
  if [ "$got" -eq "$1" ]; then echo "ok   $3"; else echo "FAIL $3 (exit $got, wanted $1)"; cat "$work/out"; fails=1; fi
}
expect 0 "$work/good" "a dependency on Central resolves"
expect 1 "$work/bad" "a dependency that is not on Central is refused"
grep -q 'not on Central' "$work/out" || { echo "FAIL the refusal does not say 'not on Central'"; cat "$work/out"; fails=1; }
expect 0 "$work/testonly" "a test-scope dependency that is not on Central is ignored"
exit $fails
