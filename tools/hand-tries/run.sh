#!/bin/sh
# Builds the agent, unzips the Windows app as built and runs the tries in it (issue #2967). GitHub's Windows computers only.
set -eu
[ "${RUNNER_ENVIRONMENT:-}" = github-hosted ] && [ "${RUNNER_OS:-}" = Windows ] || { echo "runs on GitHub's Windows computers only" >&2; exit 2; }

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
WORK="$ROOT/target/hand-tries"
rm -rf "$ROOT/target/hand-tries"
mkdir -p "$WORK/classes"
javac -encoding UTF-8 -d "$WORK/classes" "$ROOT/tools/hand-tries/HandTries.java"
printf 'Premain-Class: HandTries\n' > "$WORK/manifest"
jar --create --file "$WORK/hand-tries.jar" --manifest "$WORK/manifest" -C "$WORK/classes" .

# Git Bash on the runners has no unzip
"$ROOT/tools/ci/unzip-any.sh" "$(echo "$ROOT"/target/desktop-release/unbbayes-*-windows-x64.zip)" "$WORK/app"

# the ZIP has a folder of its own around the app
EXE=$(find "$WORK/app" -name UnBBayes.exe | head -n 1)
[ -n "$EXE" ] || { echo "no UnBBayes.exe in the ZIP" >&2; ls "$WORK/app" >&2; exit 1; }
echo "app: $EXE"
find "$WORK/app" -path '*unbbayes.prs.mebn.editor*' -name '*.jar' | grep . || { echo "the app has no new editor" >&2; exit 1; }

# tries NAME [java options]: the whole script once, with an example and pictures of its own
tries() {
	RUN="$WORK/$1"
	shift
	mkdir -p "$RUN/pictures"
	# the model is copied so that nothing of the checkout is changed
	cp -r "$ROOT/examples/mebn/StarTrek" "$RUN/StarTrek"
	# the run before chose the new editor: a new user has no choice kept
	MSYS_NO_PATHCONV=1 reg delete 'HKCU\Software\JavaSoft\Prefs\unbbayes\gui\mebn' /f >/dev/null 2>&1 || true
	# the window of Core 5.0, which MEBN 2.0 comes out with
	# the app reads its options from JAVA_TOOL_OPTIONS, as check-launcher.sh does; the paths have no spaces
	HAND_TRIES_EXAMPLE="$(cygpath -w "$RUN/StarTrek/StarTrek.ubf")" \
	JAVA_TOOL_OPTIONS="-javaagent:$(cygpath -m "$WORK/hand-tries.jar")=$(cygpath -m "$RUN/pictures") -Dunbbayes.window=new $*" \
		timeout 900 "$EXE"
}

# the runner's own console window would cover the app
powershell.exe -NoProfile -Command '(New-Object -ComObject Shell.Application).MinimizeAll()'

status=0
tries 100 || status=1
tries 150 -Dsun.java2d.uiScale=1.5 || status=1

# a short run for people who add MEBN's own ZIP: the app's MEBN is taken out, and the ZIP goes where a user's plug-ins go
PLUGINS=$(dirname "$(find "$WORK/app" -type d -name 'unbbayes.prs.mebn.editor' | head -n 1)")
mkdir -p "$WORK/taken-out"
mv "$PLUGINS"/unbbayes.prs.mebn* "$PLUGINS"/unbbayes.io.mebn* "$WORK/taken-out/"
echo "taken out of the app: $(ls "$WORK/taken-out" | tr '\n' ' ')"
USER_PLUGINS="$(cygpath -u "$USERPROFILE")/.unbbayes/plugins"
# the app made the folder in the runs before; MEBN must not be in it
! ls -d "$USER_PLUGINS"/unbbayes.prs.mebn* >/dev/null 2>&1 || { echo "a user's MEBN is there already: $USER_PLUGINS" >&2; exit 1; }
"$ROOT/tools/ci/unzip-any.sh" "$(echo "$ROOT"/modules/unbbayes.prs.mebn/target/unbbayes.prs.mebn-*-dist.zip)" "$USER_PLUGINS"
echo "added by the user: $(ls "$USER_PLUGINS" | tr '\n' ' ')"
HAND_TRIES_MEBN=added tries added || status=1
exit $status
