#!/bin/sh
# Scores one LPD script of today's language with the real MEBN compiler.
#   harness/today/run.sh INPUT.json   -> one JSON object on stdout
# INPUT.json: the item's context fields (see harness/items_structured.json) plus "script".
# A JSON array of such inputs gives a JSON array of answers.
# Builds on first use (see build.sh). Nothing opens a window; the display agent keeps any on the top monitor.
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
[ -f "$HERE/build/runcp.txt" ] || sh "$HERE/build.sh" >&2
export JAVA_TOOL_OPTIONS="-javaagent:/Users/rommelnc/Developer/unbbayes/dev-display/window-placement.jar -Dapple.awt.UIElement=true"
exec java -Djava.awt.headless=true -cp "$(cat "$HERE/build/runcp.txt")" R6Today "$1" 2>/dev/null
