#!/usr/bin/env bash
# Dry run of the plug-ins' Maven Central publication (#2040, docs/design/maven-central.md item 5): for every
# module in plugins.txt, builds and signs its bundle with a throwaway key, checks it, and uploads nothing.
# The same steps as dry-run-learning.sh (#1482), for any number of plug-ins that each pin a released core.
#
#   tools/release/central/dry-run-plugins.sh [LOCAL_REPO]      # from anywhere; needs java, mvn, gpg, python3
#
# Everything Maven writes goes to a throwaway local repository made here and deleted at the end, never to
# ~/.m2. LOCAL_REPO, if given, is read only (maven.repo.local.tail): CI passes its cache there.
#
# 1. A throwaway GPG key (one day, never published); no Central token is set, so nothing can be uploaded.
# 2. The core is installed from this checkout into the throwaway repository, for the core's tests jar (#1642):
#    page tests take TutorialPage from it, at test scope only, and Maven resolves it even when tests are skipped.
# 3. Each plug-in, in the list's order: while its version is a SNAPSHOT, the release check must refuse it; the
#    run then gives it a release version (<x.y.z>-dryrun1), put back at the end. With a release version the
#    check must pass with nothing switched off; then the bundle is built and every file Central needs is checked.
#    A plug-in whose pinned core is not on Central yet is skipped with a ::warning::, except on a plugins-v* tag
#    run, where it fails (plugins-tag.sh, #2062).
# 4. The bundle's POM is the one Central users get: no SNAPSHOT, no test-scope dependency, and the released core
#    that the module pins (unbbayes.core.release).
set -euo pipefail

root=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$root"
here="$root/tools/release/central"

modules=()
while IFS= read -r line; do
  line=${line%%#*}
  line=$(echo "$line" | tr -d '[:space:]')
  [ -n "$line" ] && modules+=("$line")
done < "$here/plugins.txt"
[ "${#modules[@]}" -gt 0 ] || { echo "::error::plugins.txt lists no module"; exit 1; }

work=$(mktemp -d)
# put every POM back whatever happens (the run edits their versions), then delete the throwaway repository
mkdir "$work/poms"
for m in "${modules[@]}"; do
  test -f "$m/pom.xml" || { echo "::error::plugins.txt names $m, which has no pom.xml"; exit 1; }
  mkdir -p "$work/poms/$m"
  cp "$m/pom.xml" "$work/poms/$m/pom.xml"
done
restore() {
  for m in "${modules[@]}"; do cp "$work/poms/$m/pom.xml" "$root/$m/pom.xml"; done
  rm -rf "$work"
}
trap restore EXIT

# 0. The local repository: throwaway, with the caller's one (if any) behind it, read only.
repo="$work/m2"
mkdir -p "$repo"
export MAVEN_ARGS="${MAVEN_ARGS:+$MAVEN_ARGS }-Dmaven.repo.local=$repo${1:+ -Dmaven.repo.local.tail=$1}"
echo "Maven local repository for this dry run: $repo${1:+ (reads $1, writes nothing there)}"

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

# Reads the project's own artifactId (a direct child of <project>).
artifact_id() {
  python3 - "$1" <<'PY'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
ns = root.tag[:root.tag.index("}") + 1] if root.tag.startswith("{") else ""
print((root.findtext(ns + "artifactId") or "").strip())
PY
}

# Checks one module's bundle: every file Central requires, every signature valid, and the published POM.
check_bundle() {
  local pom=$1 artifact=$2 version=$3 core=$4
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
  "$here/check-published-pom.sh" "$dir/$artifact-$version.pom" "$core" || { cat "$dir/$artifact-$version.pom"; exit 1; }
  echo "$artifact $version: bundle $(du -h "$bundle" | cut -f1), signed and checked, POM clean, nothing uploaded"
}

# 3. and 4. Each plug-in, in the list's order.
skipped=0
core_ok=
core_missing=
for m in "${modules[@]}"; do
  pom="$m/pom.xml"
  artifact=$(artifact_id "$pom")
  core=$("$here/pom-version.sh" "$pom" unbbayes.core.release)
  # a SNAPSHOT pin: this plug-in is skipped with a ::warning::, but it is an error on a plugins-v* tag (#1438)
  pin=0
  "$here/plugins-tag.sh" --pin "$artifact" "$core" || pin=$?
  case $pin in
    0) ;;
    3) skipped=$((skipped + 1)); continue;;
    *) exit "$pin";;
  esac
  # A plug-in may pin a released core that is not on Central yet (Monte Carlo pins 4.50.0, whose upload is held to
  # 2027-01-01 UTC by Central's monthly cap, #1038, #2062). On a push, a PR or another team's tag that plug-in is
  # skipped with a ::warning::, as dry-run-learning.sh does for Learning (#2647); on a plugins-v* tag, the only
  # run that publishes plug-ins, it is a hard error. The check is the download, not a version list, so the skip
  # ends by itself once the core is on Central.
  # Each core version is looked up once (most plug-ins share one core): a Maven start per plug-in cost the job
  # about 30 s (#2062). The answer is kept in core_ok / core_missing, space-separated versions.
  if [[ " $core_missing " == *" $core "* ]]; then
    resolved=no
  elif [[ " $core_ok " == *" $core "* ]]; then
    resolved=yes
  elif mvn -B -q -ntp dependency:copy -Dartifact="org.unbbayes:unbbayes:$core" -DoutputDirectory="$work/core-$core" >"$work/core.log" 2>&1; then
    resolved=yes; core_ok="$core_ok $core"
  else
    resolved=no; core_missing="$core_missing $core"
  fi
  if [ "$resolved" = no ]; then
    if "$here/plugins-tag.sh"; then
      echo "::error::$artifact pins core org.unbbayes:unbbayes:$core, which cannot be resolved: a plug-ins release must fail hard"
      cat "$work/core.log"; exit 1
    fi
    echo "::warning::$artifact dry run skipped: its pinned core $core is not on Central yet"
    skipped=$((skipped + 1))
    continue
  fi
  version=$("$here/pom-version.sh" "$pom")
  case "$version" in
    *-SNAPSHOT)
      if mvn -B -f "$pom" -P release validate >"$work/enforcer.log" 2>&1; then
        echo "::error::mvn -P release validate passed on a SNAPSHOT $artifact: the check is not working"; exit 1
      fi
      grep -q 'cannot have a SNAPSHOT version' "$work/enforcer.log" || grep -q 'SNAPSHOT version' "$work/enforcer.log" || {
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
  echo "released-dependencies check passes for $artifact $version on core $core"
  # deploy passes through install (into the throwaway repository): a later plug-in on the list then finds it
  mvn -B -f "$pom" -P release -DskipTests -DskipUpload=true deploy
  check_bundle "$pom" "$artifact" "$version" "$core"
done
echo "Plug-ins dry run complete: $((${#modules[@]} - skipped)) bundle(s), $skipped skipped (their core is not released or not on Central yet), nothing uploaded, nothing written outside $work"
