#!/usr/bin/env bash
# Tests of jpf-bundle.sh with a throwaway key (#1657): the bundle has every file Central needs, the signatures and
# checksums are valid, and the jar is the one in lib/repository byte for byte. Nothing is uploaded. Needs gpg, jar, zip.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
export GNUPGHOME="$work/gnupg"
mkdir -m 700 "$GNUPGHOME"
pass=$(python3 -c 'import secrets; print(secrets.token_hex(16))')
gpg --batch --pinentry-mode loopback --passphrase "$pass" --quick-gen-key 'UnBBayes dry run <dry-run@invalid.example>' rsa2048 sign 1d 2>/dev/null
export MAVEN_GPG_PASSPHRASE=$pass
unset CENTRAL_TOKEN_USER CENTRAL_TOKEN_PASSWORD

zipfile=$("$here/jpf-bundle.sh" "$work/out" | tail -1)
version=$(basename "$zipfile" .zip); version=${version#jpf-bundle-}
mkdir "$work/x"; unzip -q "$zipfile" -d "$work/x"
dir="$work/x/org/unbbayes/thirdparty/jpf/$version"
fails=0
check() { if eval "$2"; then echo "ok   $1"; else echo "FAIL $1"; fails=1; fi; }

for f in "jpf-$version.jar" "jpf-$version-sources.jar" "jpf-$version-javadoc.jar" "jpf-$version.pom"; do
  for ext in "" .asc .md5 .sha1 .sha256; do
    check "bundle has $f$ext" "test -s '$dir/$f$ext'"
  done
  check "signature of $f verifies" "gpg --batch --verify '$dir/$f.asc' '$dir/$f' 2>/dev/null"
  check "sha1 of $f matches" "[ \"\$(shasum -a 1 '$dir/$f' | cut -d' ' -f1)\" = \"\$(cat '$dir/$f.sha1')\" ]"
  check "sha256 of $f matches" "[ \"\$(shasum -a 256 '$dir/$f' | cut -d' ' -f1)\" = \"\$(cat '$dir/$f.sha256')\" ]"
done
src="$root/lib/repository/org/unbbayes/thirdparty/jpf/$version"
check "the jar is the one in lib/repository" "cmp -s '$dir/jpf-$version.jar' '$src/jpf-$version.jar'"
check "the sources jar is the one in lib/repository" "cmp -s '$dir/jpf-$version-sources.jar' '$src/jpf-$version-sources.jar'"
check "the POM is the one in lib/repository" "cmp -s '$dir/jpf-$version.pom' '$src/jpf-$version.pom'"
check "the javadoc jar carries the README" "unzip -l '$dir/jpf-$version-javadoc.jar' | grep -q README.txt"
check "no file sits outside org/unbbayes/thirdparty/jpf/$version" "[ -z \"\$(unzip -Z1 '$zipfile' | grep -v '/\$' | grep -v '^org/unbbayes/thirdparty/jpf/$version/')\" ]"
# a tampered jar must fail its signature
echo x >> "$dir/jpf-$version.jar"
check "a changed jar fails its signature" "! gpg --batch --verify '$dir/jpf-$version.jar.asc' '$dir/jpf-$version.jar' 2>/dev/null"
exit $fails
