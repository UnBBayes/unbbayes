#!/usr/bin/env bash
# Usage: tools/ci/unzip-any.sh <file.zip> <folder>
# Unpacks a ZIP into a folder with whichever tool the runner has (issue #1279). GitHub's Windows
# images stopped shipping `unzip` in Git Bash, which turned every launcher job red, so try in turn:
#   1. unzip  - Linux and macOS images
#   2. 7z     - preinstalled on the Windows images
#   3. jar    - any job that set up a JDK
#   4. Windows' own tar.exe (bsdtar, reads ZIPs); not Git Bash's GNU tar, which can't
# The folder is created if missing. Exits non-zero, naming the tools it looked for, if none is found.
# Checked by tools/ci/test-unzip-any.sh (run by unbbayes.tools.UnzipAnyTest).
set -eu
if [ $# -ne 2 ]; then
  echo "usage: $0 <file.zip> <folder>" >&2
  exit 2
fi
zip=$1
dir=$2
if [ ! -f "$zip" ]; then
  echo "unzip-any: no such file: $zip" >&2
  exit 1
fi
mkdir -p "$dir"
if command -v unzip >/dev/null 2>&1; then
  unzip -q "$zip" -d "$dir"
elif command -v 7z >/dev/null 2>&1; then
  7z x -y -bd -o"$dir" "$zip" >/dev/null
elif command -v jar >/dev/null 2>&1; then
  # jar extracts into the current folder, so give it an absolute path to the ZIP
  abs="$(cd "$(dirname "$zip")" && pwd)/$(basename "$zip")"
  (cd "$dir" && jar xf "$abs")
elif [ -n "${SYSTEMROOT:-}" ] && [ -x "$SYSTEMROOT/System32/tar.exe" ]; then
  "$SYSTEMROOT/System32/tar.exe" -xf "$zip" -C "$dir"
else
  echo "unzip-any: found none of unzip, 7z, jar or Windows tar.exe to unpack $zip" >&2
  exit 1
fi
