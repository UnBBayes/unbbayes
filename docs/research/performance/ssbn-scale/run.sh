#!/bin/bash
# One point of the study: run.sh MODEL ARM N [warm], for example: run.sh startrek default 4 warm
# Install the core and the modules first (mvn install). Prints one CSV line; the columns are runs.csv's, after "kind".
# XMX sets the heap (default 8g). JAVA_OPTS adds JVM options, such as a flight recording for a profile.
set -e
here="$(cd "$(dirname "$0")" && pwd)"
cd "$here/../../../../modules/unbbayes.prs.mebn.ssbn.noisymax"
cp_file="${CP_FILE:-target/ssbn-scale-classpath.txt}"
[ -f "$cp_file" ] || mvn -q dependency:build-classpath -Dmdep.outputFile="$cp_file"
# The harness opens no window; UIElement keeps macOS from giving the JVM the keyboard focus.
java -Dapple.awt.UIElement=true -Xmx"${XMX:-8g}" $JAVA_OPTS -cp "target/classes:$(cat "$cp_file")" \
	"$here/ScalePoint.java" "$@" 2>/dev/null | grep '^ROW' | cut -d, -f2-
