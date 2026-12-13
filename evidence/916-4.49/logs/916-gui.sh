#!/usr/bin/env bash
# #916: run every GUI tutorial scenario in-process on its installed download (light theme only),
# painting the windows (printAll) into target/916-shots/<Scenario>/. One line per scenario in 916-gui.txt.
cd "$(dirname "$0")/.." || exit 1
export JAVA_TOOL_OPTIONS="-javaagent:~/Developer/unbbayes/dev-display/window-placement.jar -Dapple.awt.UIElement=true"
export THEMES=light
C=target/plugin-check/check
S=target/916-shots
mkdir -p $S
: > target/916-gui.txt
d() { ls -d $C/$1-*-dist | head -1; }

# Metaphor needs both metaphor plug-ins in one download
M=target/916-metaphor-dist
rm -rf $M && cp -R "$(d unbbayes.metaphor)" $M && cp -R "$(d unbbayes.metaphor.afin)"/plugins/unbbayes.metaphor.afin-* $M/plugins/
# PRM.ru: a copy of the Derby database, since Derby writes into it
P=$(d unbbayes.prs.prm2)
rm -rf target/916-prmru && mkdir -p target/916-prmru && cp -R $P/plugins/unbbayes.prs.prm2-*/examples/bloodType/BloodType.db target/916-prmru/
B=$(ls -d target/plugin-check/base/unbbayes-*/ | head -1)

run() { # scenario home input
	local sc=$1 home=$2 in=$3 log=$S/$1.log
	timeout 300 env UNBBAYES_HOME="$home" tools/docs-screenshots/capture.sh "$sc" "$in" "$S/$sc" > "$log" 2>&1
	local rc=$? n=$(ls "$S/$sc/light" 2>/dev/null | grep -c png)
	local ex=$(grep -c -E 'Exception|Error' "$log")
	echo "$sc rc=$rc pngs=$n exceptions=$ex" | tee -a target/916-gui.txt
}

L=$(d unbbayes.learning)
run FirstNetworkTutorial "$B" examples/bn/net/asia.net
run InfluenceDiagramTutorial "$B" examples/bn/net/oil-wildcatter.net
run FileFormatsTutorial "$B" "$B/examples/bn/dne/Threat_Assessment.dne"
run LearningTutorial "$L" modules/unbbayes.learning/examples/Chest_Clinic.txt
I=$(d unbbayes.learning.incrementalLearning)
run IncrementalLearningTutorial "$I" "$(ls -d $I/plugins/unbbayes.learning.incrementalLearning-*/examples)"
D=$(d unbbayes.datamining)
run DataMiningTutorial "$D" "$(ls $D/plugins/unbbayes.datamining-*/examples/weather.nominal.arff)"
J=$(d unbbayes.prs.bn.incrementalJT)
run IncrementalJunctionTreeTutorial "$J" examples/bn/net/Pathfinder.net
X=$(d unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm)
run MostProbableExplanationTutorial "$X" examples/bn/net/asia.net
N=$(d unbbayes.prs.bn.inference.extension.NoisyMax)
run NoisyMaxTutorial "$N" "$(ls $N/plugins/unbbayes.prs.bn.inference.extension.NoisyMax-*/examples/Fever.net)"
G=$(d unbbayes.simulation.sampling.GibbsSampling)
run ApproximateInferenceTutorial "$G" examples/bn/net/asia.net
Ms=$(d unbbayes.prs.msbn)
run MSBNTutorial "$Ms" "$(ls -d $Ms/plugins/unbbayes.prs.msbn-*/examples/msbn/starTrek)"
O=$(d unbbayes.prs.oobn)
run OOBNTutorial "$O" "$(ls $O/plugins/unbbayes.prs.oobn-*/examples/oobn/StarTrek/HarmPotentialST4T3.oobn)"
Me=$(d unbbayes.prs.mebn)
run MebnTutorial "$Me" modules/unbbayes.prs.mebn/examples/mebn/StarTrek/StarTrek.ubf
Nm=$(d unbbayes.prs.mebn.ssbn.noisymax)
run MebnNoisyMaxTutorial "$Nm" modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf
Mg=$(d unbbayes.prs.mebn.simulation.sampling.GibbsSampling)
run MebnGibbsTutorial "$Mg" modules/unbbayes.prs.mebn.ssbn.noisymax/examples/or.ubf
P2=$(d unbbayes.prs.mebn.ontology.prowl2.textmode)
run Prowl2Tutorial "$P2" "$(ls $P2/plugins/unbbayes.prs.mebn.ontology.prowl2.textmode-*/resources/VehicleIdentification/VehicleIdentification.ubf)"
Pp=$(d unbbayes.gui.mebn.ontology.protege)
run Prowl2ProtegeTutorial "$Pp" "$(ls $Pp/plugins/unbbayes.gui.mebn.ontology.protege-*/examples/VehicleIdentification/VehicleIdentification.ubf)"
Md=$(d unbbayes.prs.medg)
run MedgTutorial "$Md" "$(ls $Md/plugins/unbbayes.prs.medg-*/examples/fisher/fisher.ubf)"
run MetaphorTutorial "$M" "$M/examples/bn/net/Cardio7Final4.net"
Ml=$(d unbbayes.prs.mln)
run MlnTutorial "$Ml" "$(ls -d $Ml/plugins/unbbayes.prs.mln-*/samples/smoke)"
Pr=$(d unbbayes.prs.prm)
run PrmTutorial "$Pr" "$(ls $Pr/plugins/unbbayes.prs.prm-*/examples/BloodType_AUX.sql)"
run PrmRuTutorial "$P" target/916-prmru/BloodType.db
Sb=$(d unbbayes.prs.sbn.plugin)
run SbnTutorial "$Sb" "$(ls $Sb/plugins/unbbayes.prs.sbn.plugin-*/examples/intruder.net)"
U=$(d unbbayes.model.umpst)
run UmpstTutorial "$U" "$PWD/target/916-umpst/procurement.ump"
Pr2=$(d unbbayes.prs.mebn.softprwol)
run Prowl2RlTutorial "$Pr2" "$(ls $Pr2/plugins/unbbayes.gui.mebn.prowl2rl-*/examples/FraudInPublicProcurement.ubf)"
