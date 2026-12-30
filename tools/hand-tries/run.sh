#!/bin/sh
# Builds the agent, unzips the Windows app as built and runs the tries in it (issue #2967). GitHub's Windows computers only.
set -eu
[ "${RUNNER_ENVIRONMENT:-}" = github-hosted ] && [ "${RUNNER_OS:-}" = Windows ] || { echo "runs on GitHub's Windows computers only" >&2; exit 2; }

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
WORK="$ROOT/target/hand-tries"
rm -rf "$ROOT/target/hand-tries"
mkdir -p "$WORK/classes" "$WORK/pictures"
javac -encoding UTF-8 -d "$WORK/classes" "$ROOT/tools/hand-tries/HandTries.java"
printf 'Premain-Class: HandTries\n' > "$WORK/manifest"
jar --create --file "$WORK/hand-tries.jar" --manifest "$WORK/manifest" -C "$WORK/classes" .

# Git Bash on the runners has no unzip
"$ROOT/tools/ci/unzip-any.sh" "$(echo "$ROOT"/target/desktop-release/unbbayes-*-windows-x64.zip)" "$WORK/app"

# the model is copied so that nothing of the checkout is changed
cp -r "$ROOT/examples/mebn/StarTrek" "$WORK/StarTrek"
export HAND_TRIES_EXAMPLE="$(cygpath -w "$WORK/StarTrek/StarTrek.ubf")"

# the ZIP has a folder of its own around the app
EXE=$(find "$WORK/app" -name UnBBayes.exe | head -n 1)
[ -n "$EXE" ] || { echo "no UnBBayes.exe in the ZIP" >&2; ls "$WORK/app" >&2; exit 1; }
echo "app: $EXE"
find "$WORK/app" -path '*unbbayes.prs.mebn.editor*' -name '*.jar' | grep . || { echo "the app has no new editor" >&2; exit 1; }

# the app reads its options from JAVA_TOOL_OPTIONS, as check-launcher.sh does; the paths have no spaces
JAVA_TOOL_OPTIONS="-javaagent:$(cygpath -m "$WORK/hand-tries.jar")=$(cygpath -m "$WORK/pictures")" \
	timeout 900 "$EXE"
