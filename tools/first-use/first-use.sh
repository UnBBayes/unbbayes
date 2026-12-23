#!/usr/bin/env bash
# First-use evidence for a release kit (release kit item 9), reusable from release to release (#1850; the Core 4.49.0
# run was reports/core-4.49.0/first-use/first-use.sh). For each plug-in the release ships: a fresh unzip of the core
# download, the plug-in installed as docs/get-started/install.md step 3 says (its ZIP, and the ZIPs it needs, unzipped
# into plugins/), an empty user folder, the launcher, and one task painted with printAll.
# Then the KNOWN-ANSWER check: what the scenario printed is compared with the values pinned in expected.txt
# (known_answers.py, the same way for every plug-in); a wrong answer fails the run (exit 1).
#
# Usage: first-use.sh <repo> <try-it folder> <scratch> <kit folder>
#   <repo>       a checkout of UnBBayes (the scenarios and capture.sh are in tools/docs-screenshots)
#   <try-it>     the folder with the core and plug-in ZIPs and SHA256SUMS.txt
#   <scratch>    where the installs are made (removed and recreated)
#   <kit>        where logs and screenshots go (the release's report folder)
# Rows: core (Asia), prm (classic PRM, BloodType_AUX: George Washington's blood type), learning (Chest_Clinic: learned arcs and probabilities), prm-ru (schema only, see below),
# prowl2-protege (VehicleIdentification: the SSBN's probabilities).
# The GUI rules apply: window-placement agent (WINDOW_PLACEMENT_JAR), apple.awt.UIElement, printAll, no mouse or
# keyboard control.
set -o pipefail
REPO="${1:?repo}"; TRY="${2:?try-it folder}"; S="${3:?scratch}"; KIT="${4:?kit folder}"
HERE="$(cd "$(dirname "$0")" && pwd)"
AGENT="${WINDOW_PLACEMENT_JAR:?set WINDOW_PLACEMENT_JAR to the window-placement agent (it moves every window to the top monitor)}"
GUI="-javaagent:$AGENT -Dapple.awt.UIElement=true"
CORE="$(ls "$TRY"/unbbayes-*-dist.zip | head -1)"
FAILED=0
echo "== $(date -u +%FT%TZ) first use, $(java -version 2>&1 | grep -v '^Picked up ' | head -1)"
echo "== checksums"; (cd "$TRY" && shasum -a 256 -c SHA256SUMS.txt) || FAILED=1
run() { # name, scenario, example (relative to the install), has-known-answers (yes|no), plug-in ZIP patterns...
	name="$1"; scenario="$2"; example="$3"; known="$4"; shift 4
	D="${S:?}/${name:?}"; rm -rf "${D:?}"; mkdir -p "$D/home" "$D/install" "$KIT/shots"
	echo; echo "==== $name"
	echo "== unzip the core download: $(basename "$CORE")"; unzip -q "$CORE" -d "$D/install"
	H="$(ls -d "$D"/install/*/ | head -1)"; H="${H%/}"
	for z in "$@"; do zip="$(ls "$TRY"/$z | head -1)"; echo "== install: unzip $(basename "$zip") into plugins/"; unzip -q "$zip" -d "$H/plugins"; done
	ls "$H/plugins" | sed 's/^/   /'
	echo "== empty user home: $D/home ($(ls -A "$D/home" | wc -l | tr -d ' ') entries)"
	echo "== launcher: unbbayes.sh for 25 s"
	(cd "$H" && exec env JAVA_TOOL_OPTIONS="$GUI -Duser.home=$D/home" ./unbbayes.sh > "$KIT/$name-launcher.log" 2>&1) &
	pid=$!
	sleep 25
	if kill -0 "$pid" 2>/dev/null; then echo "launcher: Java process $pid running after 25 s"; else echo "launcher: NOT RUNNING"; FAILED=1; fi
	echo "launcher log exceptions: $(grep -c -E 'Exception|SEVERE' "$KIT/$name-launcher.log")"
	grep -m1 "window-placement" "$KIT/$name-launcher.log"
	kill "$pid"; wait "$pid" 2>/dev/null
	ex="$(ls -d $H/$example | head -1)"; echo "== one task: $scenario on ${ex#$H/}"
	rm -f "$KIT/$name-scenario.log"
	(cd "$REPO" && JAVA_TOOL_OPTIONS="$GUI -Duser.home=$D/home" UNBBAYES_HOME="$H" THEMES=light SCENARIO_LOG="$KIT/$name-scenario.log" \
		timeout 600 tools/docs-screenshots/capture.sh "$scenario" "$ex" "$KIT/shots/$name" 2>&1 | grep -v "Picked up\|^Note:")
	if [ "$known" = yes ]; then
		echo "== known answers: $name"
		python3 "$HERE/known_answers.py" "$HERE/expected.txt" "$name" "$KIT/$name-scenario.log" || FAILED=1
	else
		echo "== known answers: $name has none pinned yet (#1850: PRM - RU has no blood-type query in its tutorial)"
	fi
	echo "== user home after the runs: $(ls -A "$D/home" | tr '\n' ' ')"
}
run core FirstNetworkTutorial "examples/bn/net/asia.net" no
run learning LearningTutorial "plugins/unbbayes.learning-*/examples/Chest_Clinic.txt" yes 'unbbayes.learning-*-dist.zip'
run prm PrmTutorial "plugins/unbbayes.prs.prm-*/examples/BloodType_AUX.sql" yes 'unbbayes.prs.prm-*-dist.zip'
run prm-ru PrmRuTutorial "plugins/unbbayes.prs.prm2-*/examples/bloodType/BloodType.db" no 'unbbayes.prs.prm2-*-dist.zip'
run prowl2-protege Prowl2ProtegeTutorial "plugins/unbbayes.gui.mebn.ontology.protege-*/examples/VehicleIdentification/VehicleIdentification.ubf" yes 'unbbayes.prs.mebn-*-dist.zip' 'unbbayes.gui.mebn.ontology.protege-*-dist.zip'
echo; echo "== done $(date -u +%FT%TZ): $([ $FAILED = 0 ] && echo PASS || echo FAIL)"
exit $FAILED
