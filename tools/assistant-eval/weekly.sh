#!/usr/bin/env bash
# The weekly Assistant evaluation (#1061): the graded task set, run on the Mac, spread over 5 runs per model,
# with the report committed under tools/assistant-eval/results/<ISO week>-<model>/report.md.
# How to read the report: docs/developer/assistant-evaluation.md, "Weekly runs".
#
# Usage: weekly.sh <model> <provider> [runs-now]
#   <model>     e.g. gemini-3.5-flash-lite, qwen3.5:9b
#   <provider>  GEMINI, OLLAMA, OPENAI, ANTHROPIC or CUSTOM (as EvalRunner takes it)
#   [runs-now]  how many runs to add in this call. Default: OLLAMA all 5 at once (no quota);
#               a hosted provider 1, since Gemini's free tier allows 500 requests a day per model and one
#               full run sends about that many (#1057). Call it again on the next days until the week has 5.
#
# TASK_PREFIX=num (env) runs only the tasks whose id starts with it: for a quick check of this script, not for the
# weekly report.
#
# Each call adds run-N.jsonl to the week's folder; the first call of the week also runs the no-tools baseline
# (no-tools.jsonl). After every call the report is rebuilt from whatever runs the folder holds, so it always says
# "k of 5". Nothing is committed here: commit the folder when the week is complete (or say in the PR that it isn't).
#
# The key: a hosted provider's key comes from UNBBAYES_ASSISTANT_KEY or ~/.unbbayes/eval-keys.properties
# (gemini=...), never from the repo; it is never printed or saved (EvalRunner). Runs need no window, but the
# GUI rules hold anyway: window-placement agent and apple.awt.UIElement (WINDOW_PLACEMENT_JAR, optional here).
# Must not run on CI runners or cloud agents: they have neither the key nor a local model.
set -o pipefail
MODEL="${1:?model, e.g. gemini-3.5-flash-lite}"; PROVIDER="${2:?provider: GEMINI, OLLAMA, ...}"
case "$PROVIDER" in
	OLLAMA) RUNS_NOW="${3:-5}"; PAUSE=0 ;;
	*) RUNS_NOW="${3:-1}"; PAUSE="${PAUSE_SECONDS:-20}" ;; # stay under a free tier's requests per minute
esac
REPO="$(cd "$(dirname "$0")/../.." && pwd)"
WEEK="$(date -u +%G-W%V)"
DIR="$REPO/tools/assistant-eval/results/$WEEK-$(printf '%s' "$MODEL" | tr ':/' '--')"
mkdir -p "$DIR"
cd "$REPO" || exit 1

JTO="-Djava.awt.headless=true"
if [ -n "${WINDOW_PLACEMENT_JAR:-}" ]; then JTO="-javaagent:$WINDOW_PLACEMENT_JAR -Dapple.awt.UIElement=true $JTO"; fi
export JAVA_TOOL_OPTIONS="$JTO"

# Build the test classes once; MVN lets the org's build lock wrap Maven (MVN="mvnlock.sh mvn").
${MVN:-mvn} -o -q test-compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt || exit 1
CP="target/test-classes:target/classes:$(cat target/cp.txt)"

# the first call of the week runs the baseline too (#1060); later calls only add runs of the tools arm
ARM=tools
if [ ! -f "$DIR/no-tools.jsonl" ]; then ARM=both; fi
STARTED="$(date -u +%FT%TZ)"
java -Dunbbayes.eval.runs="$RUNS_NOW" -Dunbbayes.eval.pauseSeconds="$PAUSE" -Dunbbayes.eval.arm="$ARM" \
	-Dunbbayes.eval.saveDir="$DIR" -cp "$CP" \
	unbbayes.assistant.EvalRunner "$MODEL" "$PROVIDER" "$DIR/last-call.md" "${TASK_PREFIX:-}" | tee -a "$DIR/runs.log"
STATUS=$?
echo "$STARTED to $(date -u +%FT%TZ): $RUNS_NOW run(s), arm $ARM${TASK_PREFIX:+, only tasks $TASK_PREFIX*}, commit $(git rev-parse --short HEAD), exit $STATUS" \
	>> "$DIR/calls.txt"

# the report from every run saved so far; calls.txt is its provenance (commit and dates of each call)
PROVENANCE="Calls (UTC): $(paste -sd ';' "$DIR/calls.txt" | sed 's/;/; /g')."
java -cp "$CP" unbbayes.assistant.WeeklyReport "$DIR" "$PROVIDER $MODEL" 5 "$PROVENANCE" > /dev/null || exit 1
rm -f "$DIR/last-call.md"
echo "report: $DIR/report.md"
exit $STATUS
