#!/bin/sh
# Downloads the pinned, published UnBBayes Learning plug-in and prints the path of its jar (issue #736).
#
#   tools/release/mcp/fetch-learning.sh <dest>
#
# learning.txt holds the version and the zip's SHA-256, so what is tested is a reviewed choice, as jdks.txt does for
# the JDKs. The download is checked against it before it is unpacked into <dest>. Needs curl, unzip, and sha256sum
# or shasum. The zip stays in <dest>: a later call checks its SHA-256 again and downloads nothing.
set -eu

[ $# -eq 1 ] || { echo "usage: fetch-learning.sh <dest>" >&2; exit 2; }
dest=$1
HERE=$(cd "$(dirname "$0")" && pwd)

row=$(awk '!/^#/ && NF == 2 { print $1, $2 }' "$HERE/learning.txt")
version=${row%% *}
sum=${row#* }
name="unbbayes.learning-$version"
link="https://github.com/UnBBayes/unbbayes/releases/download/learning-v$version/$name-dist.zip"

sha256() {
	if command -v sha256sum >/dev/null 2>&1; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d ' ' -f 1
}

mkdir -p "$dest"
if [ ! -f "$dest/$name.zip" ] || [ "$(sha256 "$dest/$name.zip")" != "$sum" ]; then
	echo "fetch-learning.sh: $link" >&2
	curl -fsSL --retry 3 -o "$dest/$name.zip" "$link"
fi
actual=$(sha256 "$dest/$name.zip")
[ "$actual" = "$sum" ] || { echo "fetch-learning.sh: SHA-256 of $name.zip is $actual, expected $sum" >&2; exit 1; }
unzip -qo "$dest/$name.zip" -d "$dest"
[ -f "$dest/$name/$name.jar" ] || { echo "fetch-learning.sh: no $name/$name.jar in the zip" >&2; exit 1; }
echo "$dest/$name/$name.jar"
