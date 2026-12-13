#!/usr/bin/env bash
# #916 re-check for 4.49.0: same method as the 2026-12-08 run (evidence/916 on verify/916-plugins).
cd "$(dirname "$0")/.." || exit 1
{ source ~/.sdkman/bin/sdkman-init.sh; sdk env; } >/dev/null 2>&1
L=~/Developer/agent-org/core/mvnlock.sh
GUI="-javaagent:~/Developer/unbbayes/dev-display/window-placement.jar -Dapple.awt.UIElement=true"
st() { echo "$(date -u +%H:%M:%SZ) $*" >> target/916-progress.txt; }
export JAVA_TOOL_OPTIONS="$GUI"
st start; $L tools/plugin-check/check-plugins.sh > target/916-check-plugins.log 2>&1; st "check-plugins rc=$?"
$L mvn -B -o -fae -f modules/pom.xml surefire:test -Dtest='*PageTest' -Dsurefire.failIfNoSpecifiedTests=false > target/916-pagetests-display.log 2>&1; st "module pages display rc=$?"
$L mvn -B -o surefire:test -Dtest='unbbayes.docs.*PageTest' -Dsurefire.failIfNoSpecifiedTests=false > target/916-corepages-display.log 2>&1; st "core pages display rc=$?"
tools/plugin-check/run-api-tutorials.sh > target/916-api-tutorials.log 2>&1; st "api display rc=$?"
export JAVA_TOOL_OPTIONS="-Djava.awt.headless=true"
$L mvn -B -o -fae -f modules/pom.xml surefire:test -Dtest='*PageTest' -Dsurefire.failIfNoSpecifiedTests=false > target/916-pagetests-headless.log 2>&1; st "module pages headless rc=$?"
$L mvn -B -o surefire:test -Dtest='unbbayes.docs.*PageTest' -Dsurefire.failIfNoSpecifiedTests=false > target/916-corepages-headless.log 2>&1; st "core pages headless rc=$?"
tools/plugin-check/run-api-tutorials.sh > target/916-api-tutorials-headless.log 2>&1; st "api headless rc=$?"
export JAVA_TOOL_OPTIONS="$GUI"
docker start graphdb >/dev/null 2>&1; for i in $(seq 60); do curl -s -m 2 -o /dev/null http://localhost:7200/rest/repositories && break; sleep 2; done
target/916-gui.sh > target/916-gui-run.log 2>&1; st "gui rc=$?"
docker stop graphdb >/dev/null 2>&1
B=$(ls -d target/plugin-check/base/unbbayes-*/ | head -1); rm -rf target/916-launch; mkdir -p target/916-launch; cp -R "$B" target/916-launch/
H=$(ls -d target/916-launch/unbbayes-*); printf '# the X-ray is positive\nX: yes\n' > target/916-launch/evidence.txt
(cd "$H" && sh unbbayes.sh -n examples/bn/net/asia.net -i ../evidence.txt -q T -q L -q B) > target/916-launcher.txt 2>&1; st "launcher rc=$?"
$L mvn -B -o -fae -f modules/pom.xml test > target/916-modules-test.log 2>&1; st "module tests rc=$?"
st done
