#!/bin/sh
# Builds the MEBN plug-in classes and the harness class into harness/today/build/ (not committed).
# Offline on purpose: it uses only what Maven has already resolved for this repository.
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../../../../.." && pwd)
M="$ROOT/modules/unbbayes.prs.mebn"
B="$HERE/build"
mkdir -p "$B/classes"
export JAVA_TOOL_OPTIONS="-javaagent:/Users/rommelnc/Developer/unbbayes/dev-display/window-placement.jar -Dapple.awt.UIElement=true"
( cd "$M" && mvn -q ${MVN_FLAGS:--o} compile -DskipTests )
# The module pom also asks for the core's test-jar, which a plain checkout does not have; the
# classpath comes from a copy of the pom without that one dependency (not written into the tree).
python3 -I - "$M/pom.xml" "$M/.r6-cp-pom.xml" <<'PY'
import re, sys
s = open(sys.argv[1]).read()
n = re.sub(r'<dependency>(?:(?!</dependency>).)*?<type>test-jar</type>.*?</dependency>', '', s, flags=re.S)
open(sys.argv[2], 'w').write(n)
PY
( cd "$M" && mvn -q ${MVN_FLAGS:--o} -f .r6-cp-pom.xml dependency:build-classpath \
    -Dmdep.outputFile="$B/cp.txt" -Dmdep.includeScope=test ) || { rm -f "$M/.r6-cp-pom.xml"; exit 1; }
rm -f "$M/.r6-cp-pom.xml"
javac -nowarn -cp "$M/target/classes:$(cat "$B/cp.txt")" -d "$B/classes" "$HERE/src/R6Today.java"
echo "$M/target/classes:$B/classes:$(cat "$B/cp.txt")" > "$B/runcp.txt"
