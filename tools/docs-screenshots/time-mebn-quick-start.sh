#!/usr/bin/env bash
# Times the MEBN quick start (docs/get-started/mebn-quick-start.md, issue #1212) on a release download: unzip
# the core and the MEBN plug-in, start UnBBayes, open StarTrek.ubf, load the situation, run the first query.
#
# Usage, from the repository root:
#   tools/docs-screenshots/time-mebn-quick-start.sh <unbbayes-<version>.zip> <unbbayes.prs.mebn-<version>-dist.zip> [runs]
#
# Each run unzips both files into a new folder and starts a new Java virtual machine, so nothing is warm from the
# run before (except the operating system's file cache). The scenario, MebnQuickStart.java, measures the program's
# side of each step; this script adds the two unzips. It prints every run, then a Markdown table with the median
# of each step, ready for the issue. A run whose answer is not P(DangerToSelf__ST0_T0 = Un) = 0.7443, the number
# docs/tutorials/mebn.md gives, fails the script.
#
# Needs a display (on Linux: xvfb-run -a ...). On a desktop, the window shows while it runs: set
# JAVA_TOOL_OPTIONS to keep it off the screen you work on, as for capture.sh.
set -eo pipefail
CORE_ZIP="${1:?core zip, e.g. unbbayes-4.49.0.zip}"; MEBN_ZIP="${2:?MEBN zip, e.g. unbbayes.prs.mebn-1.21.0-dist.zip}"
RUNS="${3:-3}"
EXPECTED="0.7443"  # MEBN 1.23.1 and earlier: 0.7458 (#3149)
HERE="$(cd "$(dirname "$0")" && pwd)"
case "$CORE_ZIP" in /*) ;; *) CORE_ZIP="$PWD/$CORE_ZIP" ;; esac
case "$MEBN_ZIP" in /*) ;; *) MEBN_ZIP="$PWD/$MEBN_ZIP" ;; esac
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

# milliseconds since the epoch; macOS date has no %N, so ask Python, which both systems have
now() { python3 -c 'import time; print(int(time.time() * 1000))'; }

# The median of numbers given one per line
median() { sort -n | awk '{ v[NR] = $1 } END { if (NR % 2) print v[(NR + 1) / 2]; else print int((v[NR / 2] + v[NR / 2 + 1]) / 2) }'; }

: > "$WORK/times.txt"
for run in $(seq 1 "$RUNS"); do
	DIR="$WORK/run$run"
	mkdir -p "$DIR"
	t0=$(now); unzip -q "$CORE_ZIP" -d "$DIR"; t1=$(now)
	HOME_DIR="$(ls -d "$DIR"/unbbayes-*/ | head -1)"; HOME_DIR="${HOME_DIR%/}"
	unzip -q "$MEBN_ZIP" -d "$HOME_DIR/plugins"; t2=$(now)
	echo "run $run step unzip-core $((t1 - t0))" >> "$WORK/times.txt"
	echo "run $run step unzip-mebn $((t2 - t1))" >> "$WORK/times.txt"
	MTHEORY="$(ls "$HOME_DIR"/plugins/unbbayes.prs.mebn-*/examples/mebn/StarTrek/StarTrek.ubf)"

	# compile the scenarios once, against the download's own jar, as capture.sh does
	if [ ! -d "$WORK/classes" ]; then
		CORE_JAR="$HOME_DIR/unbbayes.jar"
		[ -f "$CORE_JAR" ] || { echo "no unbbayes.jar in $HOME_DIR" >&2; exit 1; }
		mkdir -p "$WORK/classes"
		javac -nowarn -d "$WORK/classes" -cp "$CORE_JAR:$HOME_DIR/lib/*" "$HERE"/*.java
	fi
	CP="$HOME_DIR/unbbayes.jar:$HOME_DIR/lib/*"
	OPENS=""
	for p in $(unzip -p "$HOME_DIR/unbbayes.jar" META-INF/MANIFEST.MF 2>/dev/null | tr -d '\r' | sed -n 's/^Add-Opens: //p'); do
		OPENS="$OPENS --add-opens=$p=ALL-UNNAMED"
	done
	# the light theme and English, as the page's pictures; the plug-ins come from the download's plugins folder
	( cd "$HOME_DIR" && java $OPENS -Dunbbayes.theme=light -Duser.language=en -Duser.country=US \
		-Dunbbayes.home="$HOME_DIR" -Dapple.laf.useScreenMenuBar=false -cp "$WORK/classes:$CP" \
		MebnQuickStart "$WORK/out" "$MTHEORY" ) > "$WORK/run$run.log" 2>&1 || {
		echo "run $run failed:" >&2; grep -E 'Exception|Error' "$WORK/run$run.log" | head -20 >&2; exit 1; }
	answer="$(sed -n 's/^answer DangerToSelf__ST0_T0 Un //p' "$WORK/run$run.log")"
	if [ "$answer" != "$EXPECTED" ]; then
		echo "run $run: P(Un) = '$answer', expected $EXPECTED" >&2; exit 1
	fi
	sed -n "s/^step /run $run step /p" "$WORK/run$run.log" >> "$WORK/times.txt"
	rm -rf "$DIR"
done

cat "$WORK/times.txt"
echo
echo "Median of $RUNS runs, in seconds; java -version: $(java -version 2>&1 | grep -v "Picked up" | head -1)"
echo
echo "| Step | Program time (s) |"
echo "|---|---|"
total=0
for step in unzip-core unzip-mebn start open load-kb query; do
	ms=$(awk -v s="$step" '$4 == s { print $5 }' "$WORK/times.txt" | median)
	total=$((total + ms))
	awk -v s="$step" -v ms="$ms" 'BEGIN { printf "| %s | %.2f |\n", s, ms / 1000 }'
done
awk -v ms="$total" 'BEGIN { printf "| **total** | **%.2f** |\n", ms / 1000 }'
