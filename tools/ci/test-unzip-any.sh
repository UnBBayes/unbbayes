#!/usr/bin/env bash
# Checks tools/ci/unzip-any.sh (issue #1279) with no network. Exits 0 if it
#   - unpacks a ZIP with unzip when the runner has it,
#   - falls back to jar when unzip is missing (as on the Windows images),
#   - fails with a message naming the tools when it finds none,
#   - fails on a missing ZIP.
# Each case runs with a PATH of only the tools that case should see. Run by
# unbbayes.tools.UnzipAnyTest; also runnable by hand.
set -u
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
T="$(mktemp -d)"
trap 'rm -rf "$T"' EXIT
fail=0

# a ZIP with a nested file, made with jar so the test needs only a JDK
mkdir -p "$T/src/unbbayes-1.0/examples"
printf 'hello\n' > "$T/src/unbbayes-1.0/examples/a.txt"
(cd "$T/src" && jar cfM "$T/dist.zip" unbbayes-1.0)

# usage: bin <folder name> <tool>... ; makes a folder holding links to just those tools plus the basics
bin() {
  local d="$T/bin-$1"; shift
  mkdir -p "$d"
  for tool in bash sh mkdir dirname basename pwd cat "$@"; do
    local p; p="$(command -v "$tool")" && ln -sf "$p" "$d/$tool"
  done
  echo "$d"
}

# usage: check <case> <PATH> <expected exit>
check() {
  local name=$1 path=$2 want=$3 out="$T/out-$1"
  local err; err="$(PATH="$path" bash "$HERE/unzip-any.sh" "${ZIP:-$T/dist.zip}" "$out" 2>&1)"
  local got=$?
  if [ "$got" -ne "$want" ]; then
    echo "FAIL $name: exit $got, wanted $want: $err"; fail=1; return
  fi
  if [ "$want" -eq 0 ] && [ "$(cat "$out/unbbayes-1.0/examples/a.txt" 2>/dev/null)" != hello ]; then
    echo "FAIL $name: the file was not unpacked"; fail=1; return
  fi
  echo "ok   $name"
}

if command -v unzip >/dev/null 2>&1; then
  check with-unzip "$(bin unzip unzip)" 0
fi
check jar-only "$(bin jar jar)" 0
# no tool at all: a clear error
check nothing "$(bin none)" 1
err="$(PATH="$(bin none)" bash "$HERE/unzip-any.sh" "$T/dist.zip" "$T/x" 2>&1)"
case "$err" in *"unzip, 7z, jar"*) echo "ok   message names the tools";; *) echo "FAIL message: $err"; fail=1;; esac
ZIP="$T/missing.zip" check missing-zip "$(bin unzip unzip)" 1
exit $fail
