#!/bin/sh
# Runs tools/bench/InferenceBench.java against the core build (mvn -q -DskipTests install first).
# Usage: tools/bench/run.sh [JVM options --] <command> [args]   (see README.md)
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CPFILE="$ROOT/target/bench-classpath.txt"
# rebuild the cached class path when the POM is newer than the cache
if [ ! -f "$CPFILE" ] || [ "$ROOT/pom.xml" -nt "$CPFILE" ]; then
  (cd "$ROOT" && mvn -q dependency:build-classpath -Dmdep.outputFile="$CPFILE" >/dev/null)
fi
JVM_OPTS=""
for a in "$@"; do
  if [ "$a" = "--" ]; then
    while [ "$1" != "--" ]; do JVM_OPTS="$JVM_OPTS $1"; shift; done
    shift; break
  fi
done
exec java -Xms4g -Xmx16g $JVM_OPTS -cp "$ROOT/target/classes:$(cat "$CPFILE")" "$ROOT/tools/bench/InferenceBench.java" "$@"
