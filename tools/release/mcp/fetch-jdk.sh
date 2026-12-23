#!/bin/sh
# Downloads the pinned Temurin JDK for a platform, for package.sh jlink (issue #739).
#
#   tools/release/mcp/fetch-jdk.sh <os> <arch> <dest>
#
# <os> and <arch> name a row of jdks.txt (linux x64, mac aarch64, mac x64, windows x64), which
# holds the release's URL and SHA-256. Pinning them in the repository makes the bundles
# reproducible, and the trust root is a reviewed commit rather than an API answer. The download
# is checked against that SHA-256, unpacked into <dest>/<os>-<arch>, and the JDK's home folder
# (the one with jmods/) is printed on stdout. Needs curl, sha256sum or shasum, tar and unzip.
# JDKS_FILE names another table in the same format (the desktop packager's tests use it).
set -eu

[ $# -eq 3 ] || { echo "usage: fetch-jdk.sh <os> <arch> <dest>" >&2; exit 2; }
os=$1 arch=$2 dest=$3
HERE=$(cd "$(dirname "$0")" && pwd)

row=$(awk -v os="$os" -v arch="$arch" '$1 == os && $2 == arch { print $3, $4 }' "${JDKS_FILE:-$HERE/jdks.txt}")
[ -n "$row" ] || { echo "fetch-jdk.sh: no JDK for $os $arch in jdks.txt" >&2; exit 1; }
sum=${row%% *}
link=${row#* }
name=$(basename "$link")

out="$dest/$os-$arch"
rm -rf "$out"
mkdir -p "$out"
echo "fetch-jdk.sh: $link" >&2
curl -fsSL -o "$dest/$name" "$link"
if command -v sha256sum >/dev/null 2>&1; then
	actual=$(sha256sum "$dest/$name" | cut -d ' ' -f 1)
else
	actual=$(shasum -a 256 "$dest/$name" | cut -d ' ' -f 1)
fi
[ "$actual" = "$sum" ] || { echo "fetch-jdk.sh: SHA-256 of $name is $actual, expected $sum" >&2; exit 1; }
case "$name" in
*.zip) "$HERE/../../ci/unzip-any.sh" "$dest/$name" "$out" ;; # unzip, or 7z on the Windows runners (#1783)
*) tar -xzf "$dest/$name" -C "$out" ;;
esac
rm -f "$dest/$name"

home=$(dirname "$(dirname "$(find "$out" -name java.base.jmod | head -n 1)")")
[ -f "$home/jmods/java.base.jmod" ] || { echo "fetch-jdk.sh: no jmods in $name" >&2; exit 1; }
echo "$home"
