#!/usr/bin/env bash
# Checks that every compile and runtime dependency of a pom.xml resolves from Maven Central alone (#1657).
#
#   tools/release/central/check-deps-on-central.sh [pom.xml]        (default: ./pom.xml; needs mvn and network)
#
# Core 4.49.0 reached Central naming org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1, which only lib/repository had,
# so nobody could resolve it. A mirror of "*" sends every repository the pom declares (lib/repository included)
# to Central, and an empty local repository means nothing is found in a cache. Whatever Maven then cannot
# resolve is a dependency a Central user could not resolve either.
#
# It resolves, it does not upload anything. Sets $MVN to use another mvn (the CI shim retries a failed download).
# Exit 0 when everything resolves; otherwise exit 1 with an ::error:: line for each unresolved artifact.
set -euo pipefail

pom=${1:-pom.xml}
mvn_cmd=${MVN:-mvn}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

cat > "$work/settings.xml" <<'XML'
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0">
  <mirrors>
    <mirror>
      <id>central-only</id>
      <mirrorOf>*</mirrorOf>
      <url>https://repo1.maven.org/maven2</url>
    </mirror>
  </mirrors>
</settings>
XML

# Test-only dependencies are not part of a published POM's contract, but Maven resolves them for any dependency
# goal. So a copy of the pom without its test-scope <dependency> blocks, kept next to the original (relative paths
# and ${basedir} keep their meaning), is what gets resolved. copy-dependencies needs only runtime resolution.
checked="$(dirname "$pom")/.check-deps-on-central.pom.xml"
trap 'rm -rf "$work" "$checked"' EXIT
python3 - "$pom" "$checked" <<'PY'
import re, sys
text = open(sys.argv[1], encoding='utf-8').read()
text = re.sub(r'<dependency>(?:(?!</dependency>).)*?<scope>\s*test\s*</scope>.*?</dependency>', '', text, flags=re.S)
open(sys.argv[2], 'w', encoding='utf-8').write(text)
PY
# $mvn_cmd is split on purpose: MVN may be a command with arguments
if $mvn_cmd -B -ntp -s "$work/settings.xml" -Dmaven.repo.local="$work/repo" -f "$checked" \
    dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory="$work/deps" >"$work/log" 2>&1; then
  echo "every compile and runtime dependency of $pom resolves from Central"
  exit 0
fi

# Maven names the missing artifact in "Could not find artifact g:a:jar:v" or "Could not resolve dependencies ... g:a:jar:v"
missing=$(grep -oE 'Could not (find artifact|resolve dependencies for project)[^[]*|Failure to find [^ ]+|The following artifacts could not be resolved: .*' "$work/log" | sort -u | head -10 || true)
if [ -n "$missing" ]; then
  while IFS= read -r line; do echo "::error::not on Central: $line"; done <<< "$missing"
else
  echo "::error::the dependencies of $pom did not resolve, and the log names no artifact; the end of it:"
  tail -20 "$work/log"
fi
exit 1
