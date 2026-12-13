#!/usr/bin/env bash
# Dry run of the Learning plug-ins' Maven Central publication (#1482, docs/design/maven-central.md item 5):
# builds and signs the bundles of unbbayes.learning and unbbayes.learning.incrementalLearning with a
# throwaway key, checks them, and uploads nothing. Same steps as dry-run-mcp.sh (#1477).
#
#   tools/release/central/dry-run-learning.sh      # from anywhere; changes no tracked file it leaves behind
#
# 1. A throwaway GPG key (one day, never published); no Central token is set, so nothing can be uploaded.
# 2. The core is installed from this checkout: the page tests take TutorialPage from the reactor's core
#    tests jar (#1642), the one SNAPSHOT the release check lets through, at test scope only.
# 3. unbbayes.learning: its version is final, so `mvn -P release validate` must pass with nothing switched
#    off; then the bundle is built and every file Central needs is checked and verified.
# 4. incrementalLearning: while its version is a SNAPSHOT the release check must refuse it; the dry run then
#    gives it a release version (-dryrun1) in a copy of the POM and builds and checks its bundle the same way.
set -euo pipefail

CORE_VERSION=${CORE_VERSION:-4.49.0}

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
# the project version of a POM (pom-version.sh is newer than the branch this script first went into)
pom_version() {
  python3 -c '
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
ns = root.tag[:root.tag.index("}") + 1] if root.tag.startswith("{") else ""
print((root.findtext(ns + "version") or "").strip())
' "$1"
}
work=$(mktemp -d)
incremental=modules/unbbayes.learning.incrementalLearning/pom.xml
cp "$incremental" "$work/incremental-pom.xml"
# put the incremental POM back whatever happens: the dry run edits its version
trap 'cp "$work/incremental-pom.xml" "$root/$incremental"; rm -rf "$work"' EXIT

export GNUPGHOME="$work/gnupg"
mkdir -m 700 "$GNUPGHOME"
pass=$(python3 -c 'import secrets; print(secrets.token_hex(16))')
gpg --batch --pinentry-mode loopback --passphrase "$pass" \
    --quick-gen-key 'UnBBayes dry run <dry-run@invalid.example>' rsa2048 sign 1d
MAVEN_GPG_KEY=$(gpg --batch --pinentry-mode loopback --passphrase "$pass" --armor --export-secret-keys)
MAVEN_GPG_PASSPHRASE=$pass
export MAVEN_GPG_KEY MAVEN_GPG_PASSPHRASE
unset CENTRAL_TOKEN_USER CENTRAL_TOKEN_PASSWORD

# 2. the core's tests jar for the page tests (and the core itself for the reactor build)
mvn -B -q -DskipTests install

# Checks one module's bundle: every file Central requires, every signature valid, and the POM on the
# released core.
check_bundle() {
  local pom=$1 artifact=$2 version=$3
  local bundle
  bundle="$(dirname "$pom")/target/central-publishing/central-bundle.zip"
  test -f "$bundle" || { echo "::error::no bundle at $bundle"; exit 1; }
  rm -rf "$work/bundle"
  mkdir "$work/bundle"
  unzip -q "$bundle" -d "$work/bundle"
  local dir
  dir=$(find "$work/bundle" -type d -path "*/org/unbbayes/$artifact/$version" | head -1)
  test -n "$dir" || { echo "::error::the bundle has no org/unbbayes/$artifact/$version folder:"; unzip -l "$bundle"; exit 1; }
  for f in "$artifact-$version.jar" "$artifact-$version.pom" "$artifact-$version-sources.jar" \
           "$artifact-$version-javadoc.jar"; do
    for ext in "" .asc .md5 .sha1; do
      test -f "$dir/$f$ext" || { echo "::error::$artifact bundle lacks $f$ext"; exit 1; }
    done
    gpg --batch --verify "$dir/$f.asc" "$dir/$f"
  done
  grep -q "<unbbayes.core.release>$CORE_VERSION</unbbayes.core.release>" "$dir/$artifact-$version.pom" || {
    echo "::error::the $artifact POM does not pin core $CORE_VERSION:"; cat "$dir/$artifact-$version.pom"; exit 1; }
  echo "$artifact $version: bundle $(du -h "$bundle" | cut -f1), signed and checked, nothing uploaded"
}

# 3. unbbayes.learning
learning=modules/unbbayes.learning/pom.xml
version=$(pom_version "$learning")
case "$version" in
  *-SNAPSHOT) echo "::error::unbbayes.learning is $version; the dry run expects a release version (#1503)"; exit 1;;
esac
mvn -B -f "$learning" -P release validate >"$work/enforcer.log" 2>&1 || {
  echo "::error::mvn -P release validate fails for unbbayes.learning $version:"; cat "$work/enforcer.log"; exit 1; }
echo "released-dependencies check passes for unbbayes.learning $version on core $CORE_VERSION"
# deploy passes through install: incrementalLearning then finds this version locally
mvn -B -f "$learning" -P release -DskipTests -DskipUpload=true deploy
check_bundle "$learning" unbbayes.learning "$version"

# 4. incrementalLearning
current=$(pom_version "$incremental")
case "$current" in
  *-SNAPSHOT)
    if mvn -B -f "$incremental" -P release validate >"$work/enforcer.log" 2>&1; then
      echo "::error::mvn -P release validate passed on a SNAPSHOT incrementalLearning: the check is not working"; exit 1
    fi
    grep -q 'cannot be a snapshot' "$work/enforcer.log" || grep -q 'SNAPSHOT version' "$work/enforcer.log" || {
      echo "::error::the release check failed, but not for the SNAPSHOT version:"; cat "$work/enforcer.log"; exit 1; }
    echo "released-dependencies check refuses a SNAPSHOT incrementalLearning, as it should"
    python3 - "$incremental" <<'PY'
import re, sys, pathlib
p = pathlib.Path(sys.argv[1])
s = p.read_text(encoding='utf-8')
s, n = re.subn(r'<version>([0-9][^<]*?)-SNAPSHOT</version>', r'<version>\1-dryrun1</version>', s, count=1)
assert n == 1, 'no -SNAPSHOT project version in ' + sys.argv[1]
p.write_text(s, encoding='utf-8')
PY
    ;;
esac
current=$(pom_version "$incremental")
mvn -B -f "$incremental" -P release validate >"$work/enforcer.log" 2>&1 || {
  echo "::error::mvn -P release validate fails for incrementalLearning $current:"; cat "$work/enforcer.log"; exit 1; }
mvn -B -f "$incremental" -P release -DskipTests -DskipUpload=true deploy
check_bundle "$incremental" unbbayes.learning.incrementalLearning "$current"
echo "Learning dry run complete: two bundles, nothing uploaded"
