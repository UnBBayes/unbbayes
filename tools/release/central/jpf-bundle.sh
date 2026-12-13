#!/usr/bin/env bash
# Builds the Maven Central bundle of the JPF jar that core depends on (#1657, docs/design/maven-central.md).
#
#   tools/release/central/jpf-bundle.sh <output dir>      (from the repository root; needs gpg, jar, zip, python3)
#
# Core 4.49.0 names org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1 (#1475), which lives only in lib/repository,
# so the published core did not resolve from Central (#1657). This publishes the same bytes under that name.
# Central wants the jar, a -sources.jar, a -javadoc.jar, the POM, an .asc signature and checksums for each, laid
# out as a Maven repository. The jar, the sources and the POM are copied from lib/repository unchanged (their
# stored .sha1 must still match); the javadoc jar holds a README, because this is a third-party jar with no API
# pages of its own (Central accepts that for a republish).
#
# Signing: gpg uses the default secret key of $GNUPGHOME and the passphrase in $MAVEN_GPG_PASSPHRASE. The publish
# workflow imports the maintainer's key into a temporary keyring; the dry run uses a throwaway key. No upload
# happens here. Prints the bundle path on the last line.
set -euo pipefail

out=${1:?usage: jpf-bundle.sh <output dir>}
root=$(cd "$(dirname "$0")/../../.." && pwd)
here="$root/tools/release/central"
group_path=org/unbbayes/thirdparty/jpf
src_base="$root/lib/repository/$group_path"

# the one version in lib/repository (more than one would be ambiguous)
versions=$(ls "$src_base")
[ "$(echo "$versions" | wc -l)" -eq 1 ] || { echo "::error::expected one version under $src_base, found: $versions"; exit 1; }
version=$versions
src="$src_base/$version"
[ "$("$here/pom-version.sh" "$src/jpf-$version.pom")" = "$version" ] || { echo "::error::the POM names another version than $version"; exit 1; }
case "$version" in *-SNAPSHOT) echo "::error::$version is a snapshot"; exit 1;; esac

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
stage="$work/bundle/$group_path/$version"
mkdir -p "$stage" "$out"

# 1. The files from lib/repository, unchanged: their stored sha1 must match.
for f in "jpf-$version.jar" "jpf-$version-sources.jar" "jpf-$version.pom"; do
  want=$(cut -d' ' -f1 "$src/$f.sha1")
  got=$(shasum -a 1 "$src/$f" | cut -d' ' -f1)
  [ "$want" = "$got" ] || { echo "::error::$f differs from its stored sha1 ($got, wanted $want)"; exit 1; }
  cp "$src/$f" "$stage/$f"
done

# 2. The javadoc jar: a README only.
mkdir "$work/doc"
cat > "$work/doc/README.txt" <<README
JPF $version (Java Plug-in Framework 1.5, http://jpf.sourceforge.net/), republished by UnBBayes
for UnBBayes core. This is a third-party library (LGPL 2.1), not an UnBBayes work, and it has no API
pages of its own: read the -sources.jar. The only change from the original 1.5 classes is
org.java.plugin.standard.StandardPluginClassLoader (see the POM description).
README
jar --create --file "$stage/jpf-$version-javadoc.jar" -C "$work/doc" README.txt

# 3. Signatures and checksums.
pass="$work/pass"
umask 077
printf '%s' "${MAVEN_GPG_PASSPHRASE:-}" > "$pass"
for f in "jpf-$version.jar" "jpf-$version-sources.jar" "jpf-$version-javadoc.jar" "jpf-$version.pom"; do
  gpg --batch --yes --pinentry-mode loopback --passphrase-file "$pass" --armor --detach-sign --output "$stage/$f.asc" "$stage/$f"
  (cd "$stage" && md5 -q "$f" 2>/dev/null > "$f.md5" || md5sum "$f" | cut -d' ' -f1 > "$f.md5")
  shasum -a 1 "$stage/$f" | cut -d' ' -f1 > "$stage/$f.sha1"
  shasum -a 256 "$stage/$f" | cut -d' ' -f1 > "$stage/$f.sha256"
done

# 4. The bundle: paths start at org/, as Central expects.
rm -f "$out/jpf-bundle-$version.zip"
(cd "$work/bundle" && zip -q -r "$(cd "$out" && pwd)/jpf-bundle-$version.zip" org)
echo "$(cd "$out" && pwd)/jpf-bundle-$version.zip"
