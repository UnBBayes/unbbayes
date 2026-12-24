#!/usr/bin/env bash
# Dry run of the Maven Central publication of the MCP server (#1477, docs/design/maven-central.md).
#
# The same checks as dry-run.sh, for mcp/pom.xml: the released-dependencies rule, then a signed bundle
# built with a THROWAWAY key made here. It never uploads: it passes skipUpload, sets no Central
# credentials, and never reads the real key. The core it depends on is the released one from Central
# (-Dunbbayes.version, default $CORE_VERSION below), as the real publication will have it.
#
#   tools/release/central/dry-run-mcp.sh      (from the repository root; needs java, mvn, gpg, python3)
#
# It edits mcp/pom.xml in place (the version loses its -SNAPSHOT, because the Central plug-in only
# builds a bundle for a release version), so run it on a throwaway checkout, as CI does.
set -euo pipefail

CORE_VERSION=${CORE_VERSION:-4.49.0}

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
here="$root/tools/release/central"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mvnmcp=(mvn -B -f mcp/pom.xml -P release)
# the core the server names, read before step 3 replaces it
pinned=$("$here/pom-version.sh" mcp/pom.xml unbbayes.version)

# 1. Throwaway signing key, only in this run's temporary keyring.
export GNUPGHOME="$work/gnupg"
mkdir -m 700 "$GNUPGHOME"
pass=$(python3 -c 'import secrets; print(secrets.token_hex(16))')
gpg --batch --pinentry-mode loopback --passphrase "$pass" \
    --quick-gen-key 'UnBBayes dry run <dry-run@invalid.example>' rsa2048 sign 1d
MAVEN_GPG_KEY=$(gpg --batch --pinentry-mode loopback --passphrase "$pass" --armor --export-secret-keys)
MAVEN_GPG_PASSPHRASE=$pass
export MAVEN_GPG_KEY MAVEN_GPG_PASSPHRASE
unset CENTRAL_TOKEN_USER CENTRAL_TOKEN_PASSWORD

# 2. The released-dependencies rule as the release meets it. mcp/pom.xml is 1.x-SNAPSHOT on main and
#    depends on the core's SNAPSHOT, so both refusals must show; a release build (a release version and
#    the released core) must pass.
current=$("$here/pom-version.sh" mcp/pom.xml)
case "$current" in
  *-SNAPSHOT)
    #    a) the MCP version is a SNAPSHOT: refused.
    "${mvnmcp[@]}" validate >"$work/enforcer.log" 2>&1 && {
      echo "::error::mvn -P release validate passed on a SNAPSHOT version: the check is not working"; exit 1; }
    grep -q 'cannot be a snapshot' "$work/enforcer.log" || {
      echo "::error::the release check failed, but not for the SNAPSHOT version:"; cat "$work/enforcer.log"; exit 1; }
    echo "released-dependencies check refuses a SNAPSHOT MCP version, as it should"

    python3 - <<'PY'
import re, pathlib
p = pathlib.Path('mcp/pom.xml')
s = p.read_text(encoding='utf-8')
s, n = re.subn(r'<version>([0-9][^<]*?)-SNAPSHOT</version>', r'<version>\1-dryrun1</version>', s, count=1)
assert n == 1, 'no -SNAPSHOT project version in mcp/pom.xml'
p.write_text(s, encoding='utf-8')
PY
    #    b) a release version, but the core still a SNAPSHOT: the check must name that dependency.
    if "${mvnmcp[@]}" -Dunbbayes.version=4.49.0-SNAPSHOT validate >"$work/enforcer.log" 2>&1; then
      echo "::error::mvn -P release validate passed with a SNAPSHOT core: the check is not working"; exit 1
    fi
    grep -q 'is not a release dependency' "$work/enforcer.log" || {
      echo "::error::the release check failed, but not for the SNAPSHOT core:"; cat "$work/enforcer.log"; exit 1; }
    echo "released-dependencies check names the SNAPSHOT core, as it should"
    ;;
esac

# 3. A release version on the released core: the check passes with nothing switched off. The core's
#    version is a property of the POM, and a published POM keeps the property as written, so the release
#    commit sets it in the file; the dry run does the same (a -D on the command line would not be in the
#    bundle's POM).
python3 - "$CORE_VERSION" <<'PY'
import re, sys, pathlib
p = pathlib.Path('mcp/pom.xml')
s = p.read_text(encoding='utf-8')
s, n = re.subn(r'(<unbbayes.version>)[^<]*(</unbbayes.version>)', r'\g<1>' + sys.argv[1] + r'\g<2>', s, count=1)
assert n == 1, 'no unbbayes.version property in mcp/pom.xml'
p.write_text(s, encoding='utf-8')
PY
"${mvnmcp[@]}" validate >"$work/enforcer.log" 2>&1 || {
  echo "::error::mvn -P release validate fails on core $CORE_VERSION:"; cat "$work/enforcer.log"; exit 1; }
echo "released-dependencies check passes with core $CORE_VERSION"

# 4. The bundle, built as the real publication builds it, but not uploaded.
version=$("$here/pom-version.sh" mcp/pom.xml)
# A server that needs a newer core than this one skips the bundle, with a warning (mcp-core-gate.sh).
if ! "${mvnmcp[@]}" -DskipTests -DskipUpload=true deploy 2>&1 | tee "$work/deploy.log"; then
  gate=0
  "$here/mcp-core-gate.sh" "$work/deploy.log" "$pinned" "$CORE_VERSION" || gate=$?
  [ "$gate" = 3 ] && exit 0
  exit 1
fi

# 5. Every file Central requires, and every signature valid, under the artifact's own name.
bundle=mcp/target/central-publishing/central-bundle.zip
test -f "$bundle" || { echo "::error::no bundle at $bundle"; exit 1; }
mkdir "$work/bundle"
unzip -q "$bundle" -d "$work/bundle"
dir=$(find "$work/bundle" -type d -path "*unbbayes-mcp/$version" | head -1)
test -n "$dir" || { echo "::error::the bundle has no org/unbbayes/unbbayes-mcp/$version folder:"; unzip -l "$bundle"; exit 1; }
case "$dir" in */org/unbbayes/unbbayes-mcp/*) ;; *) echo "::error::wrong groupId in the bundle: $dir"; exit 1;; esac
for f in "unbbayes-mcp-$version.jar" "unbbayes-mcp-$version.pom" "unbbayes-mcp-$version-sources.jar" \
         "unbbayes-mcp-$version-javadoc.jar"; do
  for ext in "" .asc .md5 .sha1; do
    test -f "$dir/$f$ext" || { echo "::error::bundle lacks $f$ext"; exit 1; }
  done
  gpg --batch --verify "$dir/$f.asc" "$dir/$f"
done
# the published POM names the released core, not a SNAPSHOT
grep -q "<unbbayes.version>$CORE_VERSION</unbbayes.version>" "$dir/unbbayes-mcp-$version.pom" || {
  echo "::error::the bundle's POM does not depend on core $CORE_VERSION:"; cat "$dir/unbbayes-mcp-$version.pom"; exit 1; }
echo "MCP dry run complete: bundle $(du -h "$bundle" | cut -f1), signed and checked, nothing uploaded"
