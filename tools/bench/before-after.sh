#!/bin/sh
# Before/after comparison of two builds on the speed-up workloads of #839 (Monte Carlo samplers) and
# #840 (second-order junction tree, exact evaluation). Usage (issue #1030):
#
#   tools/bench/before-after.sh <before-checkout> <after-checkout> [rounds] > before-after.csv
#
# Both checkouts must already be compiled (`mvn -q compile`; no install, so nothing is written to ~/.m2).
# The two builds run in turns, one after the other in each round, so a change in machine load hits both
# sides alike; the load average at the start of every run is written as a `#` line, because a loaded
# machine (other builds running) makes absolute times unreliable. Compare medians per workload.
# Output: the CSV of InferenceBench with a leading `build` and `round` column; `#` lines are notes.
set -e
BEFORE="$1"; AFTER="$2"; ROUNDS="${3:-3}"
[ -n "$BEFORE" ] && [ -n "$AFTER" ] || { echo "usage: $0 <before> <after> [rounds]" >&2; exit 2; }
echo "build,round,network,workload,param,samples,median_ms,min_ms,max_ms,per_unit_us,unit"
run() { # build-name checkout round command...
  name="$1"; dir="$2"; round="$3"; shift 3
  echo "# load $(sysctl -n vm.loadavg 2>/dev/null || cut -d' ' -f1-3 /proc/loadavg) $name round $round: $*"
  (cd "$dir" && tools/bench/run.sh "$@" 2>/dev/null) | grep -v '^#' | grep ',' | grep -v 'flat' \
    | sed "s/^/$name,$round,/"
}
r=1
while [ "$r" -le "$ROUNDS" ]; do
  for b in before after; do
    if [ "$b" = before ]; then d="$BEFORE"; else d="$AFTER"; fi
    run $b "$d" $r lw examples/bn/net/alarm.net 100000
    run $b "$d" $r so src/test/resources/N1N2N3_counts.net 100
    run $b "$d" $r eval examples/bn/dne/AirID_2009_new3_rnc.net TargetType UHRR_Confusion,ModulationFrequency,PRF 20000
  done
  r=$((r + 1))
done
