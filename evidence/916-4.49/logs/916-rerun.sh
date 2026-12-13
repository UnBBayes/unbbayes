#!/usr/bin/env bash
cd "$(dirname "$0")/.." || exit 1
{ source ~/.sdkman/bin/sdkman-init.sh; sdk env; } >/dev/null 2>&1
export JAVA_TOOL_OPTIONS="-javaagent:~/Developer/unbbayes/dev-display/window-placement.jar -Dapple.awt.UIElement=true" THEMES=light
C=target/plugin-check/check; S=target/916-shots
d() { ls -d $C/$1-*-dist | head -1; }
run() { local sc=$1 home=$2 in=$3 log=$S/$1.log t=${4:-300}; rm -rf "$S/$sc"
  timeout $t env UNBBAYES_HOME="$home" tools/docs-screenshots/capture.sh "$sc" "$in" "$S/$sc" > "$log" 2>&1
  echo "$sc rc=$? pngs=$(ls "$S/$sc/light" 2>/dev/null | grep -c png) exceptions=$(grep -c -E 'Exception|Error' "$log")" | tee -a target/916-gui-rerun.txt; }
: > target/916-gui-rerun.txt
run ApproximateInferenceTutorial "$(d unbbayes.simulation.likelihoodweighting.inference)" examples/bn/net/asia.net
R=target/916-prmru-dist; rm -rf $R; cp -R "$(d unbbayes.prs.prm2)" $R
run PrmRuTutorial "$R" "$(ls $R/plugins/unbbayes.prs.prm2-*/examples/bloodType/BloodType.db | head -1)"
Q=$(d unbbayes.gui.mebn.prowl2rl)
docker start graphdb >/dev/null 2>&1; for i in $(seq 60); do curl -s -m 2 -o /dev/null http://localhost:7200/rest/repositories && break; sleep 2; done
run Prowl2RlTutorial "$Q" "$(ls $Q/plugins/unbbayes.gui.mebn.prowl2rl-*/examples/FraudInPublicProcurement.ubf | head -1)" 600
docker stop graphdb >/dev/null 2>&1
Sb=$(d unbbayes.prs.sbn.plugin)
( sleep 240; p=$(pgrep -f 'SbnTutorial' | head -1); [ -n "$p" ] && jstack $p > target/916-sbn-jstack.txt 2>&1 ) &
run SbnTutorial "$Sb" "$(ls $Sb/plugins/unbbayes.prs.sbn.plugin-*/examples/intruder.net)" 600
H=target/916-launch
(cd "$H" && sh unbbayes.sh -n examples/bn/net/asia.net -i evidence.txt -q T -q L -q B) > target/916-launcher.txt 2>&1; echo "launcher rc=$?" >> target/916-gui-rerun.txt
