#!/usr/bin/env bash
# Builds target/coverage-map-agent.jar and puts JaCoCo and ASM beside it, in the versions pom.xml names (UnBBayes#2819).
# Prints the agent's JVM option on standard output, ready for JAVA_TOOL_OPTIONS; everything else goes to standard error.
# Only the nightly Build runs this, so Maven's start (a few seconds) costs pull requests nothing.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf target/agent-classes target/lib
mkdir -p target/agent-classes
mvn -B -q dependency:copy-dependencies >&2
# Java 8 class files: forks of modules that still target Java 8 must be able to load the agent
javac -nowarn --release 8 -encoding UTF-8 -cp target/lib/asm.jar -d target/agent-classes src/main/java/unbbayes/ci/coverage/*.java >&2
printf 'Premain-Class: unbbayes.ci.coverage.CoverageAgent\nCan-Retransform-Classes: true\n' > target/agent-manifest.txt
jar --create --file target/coverage-map-agent.jar --manifest target/agent-manifest.txt -C target/agent-classes .
t="$PWD/target"
echo "-javaagent:$t/coverage-map-agent.jar=jacoco=$t/lib/org.jacoco.agent-runtime.jar,asm=$t/lib/asm.jar"
