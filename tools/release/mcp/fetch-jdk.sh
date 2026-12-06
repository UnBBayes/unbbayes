#!/bin/sh
# Downloads a Temurin JDK for another platform, for package.sh jlink (issue #739).
#
#   tools/release/mcp/fetch-jdk.sh <os> <arch> <dest> [<release>]
#
# <os> and <arch> as Adoptium names them: linux x64, mac aarch64, mac x64, windows x64.
# <release> is a Temurin release name such as jdk-21.0.13.1+2 (default: the latest Java 21).
# jlink needs the host JDK and the target's jmods at exactly the same release, so a build for
# several platforms fetches one release for all of them. The download is checked against
# Adoptium's SHA-256, unpacked into <dest>/<os>-<arch>, and the JDK's home folder (the one with
# jmods/) is printed on stdout. Needs curl, jq, sha256sum or shasum, tar and unzip.
set -eu

[ $# -ge 3 ] || { echo "usage: fetch-jdk.sh <os> <arch> <dest> [<release>]" >&2; exit 2; }
os=$1 arch=$2 dest=$3 release=${4:-}
api=https://api.adoptium.net/v3

if [ -n "$release" ]; then
	# '+' in the release name must be escaped in the URL path
	url="$api/assets/release_name/eclipse/$(echo "$release" | sed 's/+/%2B/g')?os=$os&architecture=$arch&image_type=jdk"
	asset=$(curl -fsSL "$url" | jq -c '.binaries[0].package')
else
	url="$api/assets/latest/21/hotspot?os=$os&architecture=$arch&image_type=jdk&vendor=eclipse"
	asset=$(curl -fsSL "$url" | jq -c '.[0].binary.package')
fi
link=$(echo "$asset" | jq -r .link)
sum=$(echo "$asset" | jq -r .checksum)
name=$(echo "$asset" | jq -r .name)
[ -n "$link" ] && [ "$link" != null ] || { echo "fetch-jdk.sh: no JDK for $os $arch ${release:-21}" >&2; exit 1; }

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
*.zip) unzip -q "$dest/$name" -d "$out" ;;
*) tar -xzf "$dest/$name" -C "$out" ;;
esac
rm -f "$dest/$name"

home=$(dirname "$(dirname "$(find "$out" -name java.base.jmod | head -n 1)")")
[ -f "$home/jmods/java.base.jmod" ] || { echo "fetch-jdk.sh: no jmods in $name" >&2; exit 1; }
echo "$home"
