#!/usr/bin/env bash
# Proof for #1707: with the CI settings, org.unbbayes artifacts may come from repo1 (central-unbbayes) while
# everything else comes from the Google mirror (central-gcs). Needs network. Run: bash tools/ci/test-repo1-fallback.sh
# Uses a throwaway local repository (PLAYBOOK §5): never ~/.m2.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT
mkdir "$work/p"
cat > "$work/p/pom.xml" <<'XML'
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<groupId>t</groupId><artifactId>t</artifactId><version>1</version><dependencies>
<dependency><groupId>org.unbbayes</groupId><artifactId>unbbayes</artifactId><version>4.49.0</version>
<exclusions><exclusion><groupId>*</groupId><artifactId>*</artifactId></exclusion></exclusions></dependency>
<dependency><groupId>junit</groupId><artifactId>junit</artifactId><version>4.13.2</version>
<exclusions><exclusion><groupId>*</groupId><artifactId>*</artifactId></exclusion></exclusions></dependency>
</dependencies></project>
XML
(cd "$work/p" && "${MVN:-mvn}" -B -ntp -q -s "$here/settings.xml" -Dmaven.repo.local="$work/repo" \
  -Daether.remoteRepositoryFilter.groupId=true -Daether.remoteRepositoryFilter.groupId.basedir="$here/repo-filters" \
  dependency:resolve)
origin() { grep -h '^[a-z].*jar>' "$work/repo/$1/_remote.repositories" | head -1 | sed 's/.*>\(central-[a-z]*\).*/\1/'; }
ours="$(origin org/unbbayes/unbbayes/4.49.0)"; other="$(origin junit/junit/4.13.2)"
echo "org.unbbayes:unbbayes:4.49.0 came from $ours"; echo "junit:junit:4.13.2 came from $other"
[ "$ours" = central-unbbayes ] || { echo "FAIL: our artifact should come from central-unbbayes"; exit 1; }
[ "$other" = central-gcs ] || { echo "FAIL: others should come from central-gcs"; exit 1; }
echo "PASS"
