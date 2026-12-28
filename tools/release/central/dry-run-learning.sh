#!/usr/bin/env bash
# Dry run of the Learning plug-ins' Maven Central publication (#1482, docs/design/maven-central.md item 5):
# builds and signs the bundles of unbbayes.learning and unbbayes.learning.incrementalLearning with a
# throwaway key, checks them, and uploads nothing. Same steps as dry-run-mcp.sh (#1477).
#
#   tools/release/central/dry-run-learning.sh [LOCAL_REPO]      # from anywhere; needs java, mvn, gpg, python3
#
# Everything Maven writes goes to a throwaway local repository made here and deleted at the end, never to
# ~/.m2 (PLAYBOOK section 5): the run installs a core SNAPSHOT from this checkout and release versions of
# both plug-ins, and a copy of those in a shared repository would hide what Central really has.
# LOCAL_REPO, if given, is read only (Maven's maven.repo.local.tail): CI passes its cache there to save
# the downloads, and nothing the run builds is written to it.
#
# 1. A throwaway GPG key (one day, never published); no Central token is set, so nothing can be uploaded.
# 2. The core is installed from this checkout into the throwaway repository: the page tests take
#    TutorialPage from the core's tests jar (#1642), the one SNAPSHOT the release check lets through, at
#    test scope only. It is not on Central and the published POMs leave it out (flatten, below).
# 3. Each plug-in: while its version is a SNAPSHOT, the release check must refuse it; the run then gives it
#    a release version (-dryrun1) in the POM, put back at the end. With a release version the check must
#    pass with nothing switched off; then the bundle is built and every file Central needs is checked.
# 4. The bundle's POM is the one Central users get: it must name no SNAPSHOT, no test-scope dependency,
#    and the released core that the POMs pin (the unbbayes.core.release property, read with pom-version.sh).
set -euo pipefail

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
here="$root/tools/release/central"
learning=modules/unbbayes.learning/pom.xml
incremental=modules/unbbayes.learning.incrementalLearning/pom.xml

# the released core both plug-ins build on, from the POMs themselves (#1679), and they must agree
CORE_VERSION=$("$here/pom-version.sh" "$learning" unbbayes.core.release)
incremental_core=$("$here/pom-version.sh" "$incremental" unbbayes.core.release)
test "$CORE_VERSION" = "$incremental_core" || {
  echo "::error::the plug-ins pin different cores: learning $CORE_VERSION, incrementalLearning $incremental_core"; exit 1; }
# a SNAPSHOT pin: skipped with a ::warning::, but an error on a Learning tag (#1438)
pin=0
"$here/learning-core-gate.sh" --pin "$CORE_VERSION" || pin=$?
case $pin in
  0) ;;
  3) exit 0;;
  *) exit "$pin";;
esac

work=$(mktemp -d)
cp "$learning" "$work/learning-pom.xml"
cp "$incremental" "$work/incremental-pom.xml"
# put both POMs back whatever happens (the run edits their versions), then delete the throwaway repository
trap 'cp "$work/learning-pom.xml" "$root/$learning"; cp "$work/incremental-pom.xml" "$root/$incremental"; rm -rf "$work"' EXIT

# 0. The local repository: throwaway, with the caller's one (if any) behind it, read only.
repo="$work/m2"
mkdir -p "$repo"
export MAVEN_ARGS="${MAVEN_ARGS:+$MAVEN_ARGS }-Dmaven.repo.local=$repo${1:+ -Dmaven.repo.local.tail=$1}"
echo "Maven local repository for this dry run: $repo${1:+ (reads $1, writes nothing there)}"

# 0b. Can the pinned core build Learning at all? (#1088) Learning 1.16.0 implements unbbayes.actions.DataLearner,
# which no core before 4.50.0 has. On a push, a PR or a tag of anything but Learning with such a pin the dry run
# is skipped with a ::warning:: (the release block is recorded in learning-1.16.0); on a learning-v* tag it fails (#2647). The check reads
# the jar, not the version number, so the skip ends by itself when unbbayes.core.release moves.
# The pinned core is on Central, or in lib/repository, only after its release is uploaded: Core 4.50.0 is held to
# 2027-01-01 (UTC) (#1038, Maven Central's monthly cap). Until then main and pull requests cannot resolve it, so a
# push, a PR or a tag of anything but Learning skips this dry run with a ::warning:: (as for a core without
# DataLearner, below); on a Learning tag run (learning-v*) a core that cannot be resolved is a hard error. Only a
# Learning tag publishes Learning, so a web-v* or research/* tag must not go red on it (#2647).
if ! mvn -B -q -ntp dependency:copy -Dartifact="org.unbbayes:unbbayes:$CORE_VERSION" -DoutputDirectory="$work/core"; then
  if "$here/learning-core-gate.sh" --learning-tag; then
    echo "::error::the pinned core org.unbbayes:unbbayes:$CORE_VERSION cannot be resolved: a Learning release must fail hard"; exit 1
  fi
  echo "::warning::Learning dry run skipped: the pinned core $CORE_VERSION is not on Central yet (the upload is held to 2027-01-01 UTC)"
  exit 0
fi
gate=0
"$here/learning-core-gate.sh" "$work/core/unbbayes-$CORE_VERSION.jar" || gate=$?
case $gate in
  0) ;;
  3) echo "Learning dry run skipped: core $CORE_VERSION has no DataLearner"; exit 0;;
  *) exit "$gate";;
esac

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

# 2. The core's tests jar for the page tests, into the throwaway repository only.
mvn -B -q -DskipTests install

# Checks one module's bundle: every file Central requires, every signature valid, and the published POM.
check_bundle() {
  local pom=$1 artifact=$2 version=$3
  local bundle dir
  bundle="$(dirname "$pom")/target/central-publishing/central-bundle.zip"
  test -f "$bundle" || { echo "::error::no bundle at $bundle"; exit 1; }
  rm -rf "$work/bundle"
  mkdir "$work/bundle"
  unzip -q "$bundle" -d "$work/bundle"
  dir=$(find "$work/bundle" -type d -path "*/org/unbbayes/$artifact/$version" | head -1)
  test -n "$dir" || { echo "::error::the bundle has no org/unbbayes/$artifact/$version folder:"; unzip -l "$bundle"; exit 1; }
  for f in "$artifact-$version.jar" "$artifact-$version.pom" "$artifact-$version-sources.jar" \
           "$artifact-$version-javadoc.jar"; do
    for ext in "" .asc .md5 .sha1; do
      test -f "$dir/$f$ext" || { echo "::error::$artifact bundle lacks $f$ext"; exit 1; }
    done
    gpg --batch --verify "$dir/$f.asc" "$dir/$f"
  done
  # the published POM: no SNAPSHOT anywhere, no test-scope dependency, and the released core
  "$here/check-published-pom.sh" "$dir/$artifact-$version.pom" "$CORE_VERSION" || {
    cat "$dir/$artifact-$version.pom"; exit 1; }
  echo "$artifact $version: bundle $(du -h "$bundle" | cut -f1), signed and checked, POM clean, nothing uploaded"
}

# One plug-in: the release check on a SNAPSHOT (must refuse), then on a release version (must pass), then
# the bundle. Prints nothing on stdout but Maven's and the checks' own lines.
dry_run_module() {
  local pom=$1 artifact=$2 version
  version=$("$here/pom-version.sh" "$pom")
  case "$version" in
    *-SNAPSHOT)
      if mvn -B -f "$pom" -P release validate >"$work/enforcer.log" 2>&1; then
        echo "::error::mvn -P release validate passed on a SNAPSHOT $artifact: the check is not working"; exit 1
      fi
      grep -q 'cannot be a snapshot' "$work/enforcer.log" || grep -q 'SNAPSHOT version' "$work/enforcer.log" || {
        echo "::error::the release check failed, but not for the SNAPSHOT version:"; cat "$work/enforcer.log"; exit 1; }
      echo "released-dependencies check refuses a SNAPSHOT $artifact, as it should"
      python3 - "$pom" <<'PY'
import re, sys, pathlib
p = pathlib.Path(sys.argv[1])
s = p.read_bytes().decode('utf-8')
s, n = re.subn(r'<version>([0-9][^<]*?)-SNAPSHOT</version>', r'<version>\1-dryrun1</version>', s, count=1)
assert n == 1, 'no -SNAPSHOT project version in ' + sys.argv[1]
p.write_bytes(s.encode('utf-8'))
PY
      version=$("$here/pom-version.sh" "$pom")
      ;;
  esac
  mvn -B -f "$pom" -P release validate >"$work/enforcer.log" 2>&1 || {
    echo "::error::mvn -P release validate fails for $artifact $version:"; cat "$work/enforcer.log"; exit 1; }
  echo "released-dependencies check passes for $artifact $version on core $CORE_VERSION"
  # deploy passes through install (into the throwaway repository): incrementalLearning then finds Learning
  mvn -B -f "$pom" -P release -DskipTests -DskipUpload=true deploy
  check_bundle "$pom" "$artifact" "$version"
  built_version=$version
}

# 3. and 4. Learning first: incrementalLearning depends on it.
dry_run_module "$learning" unbbayes.learning
# incrementalLearning depends on Learning. Between releases that dependency is Learning's SNAPSHOT (main
# after a release bump, #1631), which the release check rightly refuses; the release commit points it at
# the released Learning, so the dry run points it at the Learning version it just built and installed in
# the throwaway repository (the POM is put back at the end).
learning_dependency=$(python3 - "$incremental" <<'PY'
import re, sys
s = open(sys.argv[1], 'rb').read().decode('utf-8')
m = re.search(r'<artifactId>unbbayes\.learning</artifactId>\s*<version>([^<]*)</version>', s)
print(m.group(1) if m else '')
PY
)
test -n "$learning_dependency" || { echo "::error::$incremental has no versioned unbbayes.learning dependency"; exit 1; }
case "$learning_dependency" in
  *-SNAPSHOT)
    python3 - "$incremental" "$built_version" <<'PY'
import re, sys, pathlib
p = pathlib.Path(sys.argv[1])
s = p.read_bytes().decode('utf-8')
s, n = re.subn(r'(<artifactId>unbbayes\.learning</artifactId>\s*<version>)[^<]*(</version>)',
               lambda m: m.group(1) + sys.argv[2] + m.group(2), s, count=1)
assert n == 1, 'no unbbayes.learning dependency in ' + sys.argv[1]
p.write_bytes(s.encode('utf-8'))
PY
    echo "incrementalLearning's dependency on Learning $learning_dependency set to $built_version for the dry run"
    ;;
esac
dry_run_module "$incremental" unbbayes.learning.incrementalLearning
echo "Learning dry run complete: two bundles, nothing uploaded, nothing written outside $work"
