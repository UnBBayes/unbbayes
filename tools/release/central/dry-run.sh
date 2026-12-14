#!/usr/bin/env bash
# Dry run of the Maven Central publication (#1476, docs/design/maven-central.md).
#
# Builds the bundle the publish workflow would upload, signs it with a THROWAWAY key made here, checks
# the bundle's contents and signatures, and checks the released-dependencies rule. It never uploads:
# it passes skipUpload, it sets no Central credentials, and the real key is never read.
#
#   tools/release/central/dry-run.sh [LOCAL_REPO]   (from the repository root; needs java, mvn, gpg, python3)
#
# LOCAL_REPO is the Maven local repository the run uses. By default it is a throwaway folder made here and
# deleted at the end, so a dry run never writes a release-looking version (this one installs, `deploy` runs
# `install` first) into ~/.m2, which every session on a machine shares. CI passes its restored cache
# (`dry-run.sh "$HOME/.m2/repository"`) to keep its downloads.
#
# It edits pom.xml in place (the version loses its -SNAPSHOT, because the Central plug-in only builds
# a bundle for a release version) and puts it back when it ends.
set -euo pipefail

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
here="$root/tools/release/central"
work=$(mktemp -d)
cp pom.xml "$work/pom.xml.orig"
trap 'cp "$work/pom.xml.orig" "$root/pom.xml"; rm -rf "$work"' EXIT

# 0. The local repository: a throwaway one unless the caller names one.
repo="${1:-$work/m2}"
mkdir -p "$repo"
export MAVEN_ARGS="${MAVEN_ARGS:+$MAVEN_ARGS }-Dmaven.repo.local=$repo"
echo "Maven local repository for this dry run: $repo"

# 1. Throwaway signing key, only in this run's temporary keyring.
export GNUPGHOME="$work/gnupg"
mkdir -m 700 "$GNUPGHOME"
pass=$(python3 -c 'import secrets; print(secrets.token_hex(16))')
gpg --batch --pinentry-mode loopback --passphrase "$pass" \
    --quick-gen-key 'UnBBayes dry run <dry-run@invalid.example>' rsa2048 sign 1d
MAVEN_GPG_KEY=$(gpg --batch --pinentry-mode loopback --passphrase "$pass" --armor --export-secret-keys)
MAVEN_GPG_PASSPHRASE=$pass
export MAVEN_GPG_KEY MAVEN_GPG_PASSPHRASE
gpg --armor --export > "$work/public.asc"
# nothing of the real publication can be present
unset CENTRAL_TOKEN_USER CENTRAL_TOKEN_PASSWORD

# 2. The released-dependencies rule, as a final release meets it. On main the project's own version is a
#    SNAPSHOT; on a release branch (release/4.49.0) it is already the release version, and the script
#    must then pass too (#1032: it failed there at "passed on a SNAPSHOT version").
current=$("$here/pom-version.sh" pom.xml)
case "$current" in
  *-SNAPSHOT)
    #    a) the project's own version is a SNAPSHOT, so the check must refuse it;
    mvn -B -P release validate >"$work/enforcer.log" 2>&1 && {
      echo "::error::mvn -P release validate passed on a SNAPSHOT version: the check is not working"; exit 1; }
    grep -q 'cannot be a snapshot' "$work/enforcer.log" || {
      echo "::error::the release check failed, but not for the SNAPSHOT version:"; cat "$work/enforcer.log"; exit 1; }
    echo "released-dependencies check refuses a SNAPSHOT version, as it should"

    #    b) with a release version, only a SNAPSHOT dependency can still stop it: the check must then name
    #       it, and a release candidate that declares its snapshots must pass.
    python3 - <<'PY'
import re, pathlib
p = pathlib.Path('pom.xml')
s = p.read_text(encoding='utf-8')
s, n = re.subn(r'<version>([0-9][^<]*?)-SNAPSHOT</version>', r'<version>\1-dryrun1</version>', s, count=1)
assert n == 1, 'no -SNAPSHOT project version in pom.xml'
p.write_text(s, encoding='utf-8')
PY
    if mvn -B -P release validate >"$work/enforcer.log" 2>&1; then
      echo "released-dependencies check passes: no SNAPSHOT dependency is left"
    else
      grep -q 'is not a release dependency' "$work/enforcer.log" || {
        echo "::error::the release check failed, but not for a SNAPSHOT dependency:"; cat "$work/enforcer.log"; exit 1; }
      echo "released-dependencies check names the SNAPSHOT dependency, as it should:"
      grep 'is not a release dependency' "$work/enforcer.log"
    fi
    ;;
  *)
    # a release version: the check as the real publication runs it must pass as it is (no SNAPSHOT
    # dependency is left once JPF is released, #1475)
    mvn -B -P release validate >"$work/enforcer.log" 2>&1 || {
      echo "::error::mvn -P release validate fails on the release version $current:"; cat "$work/enforcer.log"; exit 1; }
    echo "released-dependencies check passes on the release version $current"
    ;;
esac

# 3. A release candidate that declares its snapshots (-Drelease.allowSnapshots=true) builds, with a
#    non-snapshot version so the Central plug-in makes a bundle.
version=$("$here/pom-version.sh" pom.xml)
mvn -B -P release -Drelease.allowSnapshots=true -DskipTests -DskipUpload=true deploy

# 4. The bundle: every file Central requires, and every signature valid.
bundle=target/central-publishing/central-bundle.zip
test -f "$bundle" || { echo "::error::no bundle at $bundle"; exit 1; }
mkdir "$work/bundle"
unzip -q "$bundle" -d "$work/bundle"
dir=$(find "$work/bundle" -type d -name "$version" | head -1)
for f in "unbbayes-$version.jar" "unbbayes-$version.pom" "unbbayes-$version-sources.jar" "unbbayes-$version-javadoc.jar"; do
  for ext in "" .asc .md5 .sha1; do
    test -f "$dir/$f$ext" || { echo "::error::bundle lacks $f$ext"; exit 1; }
  done
  gpg --batch --verify "$dir/$f.asc" "$dir/$f"
done
# the tutorial test helpers jar (#1642): every module's page test needs it, so it goes to Central too. It is
# signed and checksummed like the others, holds only TutorialPage (not the core's own tests), and needs no
# sources or javadoc jar of its own.
tests_jar="unbbayes-$version-tests.jar"
for ext in "" .asc .md5 .sha1; do
  test -f "$dir/$tests_jar$ext" || { echo "::error::bundle lacks $tests_jar$ext"; exit 1; }
done
gpg --batch --verify "$dir/$tests_jar.asc" "$dir/$tests_jar"
extra=$(unzip -Z1 "$dir/$tests_jar" | grep -v '/$' | grep -v '^META-INF/' | grep -Ev '^unbbayes/docs/TutorialPage(\$.*)?\.class$' || true)
test -z "$extra" || { echo "::error::the tests jar holds more than TutorialPage:"; echo "$extra"; exit 1; }
echo "dry run complete: bundle $(du -h "$bundle" | cut -f1), signed and checked, nothing uploaded"
