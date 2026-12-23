#!/usr/bin/env bash
# Builds target/class-timeout-agent.jar with javac and jar alone (UnBBayes#2687): the agent is one source set with no
# dependency, and CI builds it in every test job, where starting Maven for it cost 6 to 9 s each time. The pom.xml
# stays for the agent's own unit tests (mvn -f tools/ci/class-timeout-agent/pom.xml test) and must produce the same
# jar: Java 8 class files and the Premain-Class entry.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf target/agent-classes
mkdir -p target/agent-classes
# Java 8 class files: forks of modules that still target Java 8 must be able to load the agent
javac -nowarn --release 8 -encoding UTF-8 -d target/agent-classes src/main/java/unbbayes/ci/timeout/*.java
printf 'Premain-Class: unbbayes.ci.timeout.Agent\n' > target/agent-manifest.txt
jar --create --file target/class-timeout-agent.jar --manifest target/agent-manifest.txt -C target/agent-classes .
