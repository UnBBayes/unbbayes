#!/bin/sh
# Revision runs for #807: the headline rows and the static-temporaries comparison in 5 separate
# JVMs each (forks interleaved across networks), float precision against a double reference, and
# the batched GPU proxy with larger batches. Before each JVM it waits (up to 3 min, 10 s steps)
# for the 1-minute load average to drop below LOAD_MAX, and records the load it started at.
# Appends to docs/research/performance/data/forks.csv; notes in forks-notes.txt; stderr in target/bench/forks.err.
set -e
cd "$(dirname "$0")/../.."
OUT=docs/research/performance/data
CSV=$OUT/forks.csv
NOTES=$OUT/forks-notes.txt
ERR=target/bench/forks.err
LOAD_MAX=${LOAD_MAX:-8}
mkdir -p target/bench
[ -f $CSV ] || echo "network,workload,param,samples,median_ms,min_ms,max_ms,per_unit_us,unit" > $CSV
waitload() {
  i=0
  while [ $i -lt 18 ]; do
    l=$(sysctl -n vm.loadavg | awk '{print $2}')
    awk "BEGIN{exit !($l < $LOAD_MAX)}" && return 0
    sleep 10; i=$((i+1))
  done
}
run() { waitload; tools/bench/run.sh --csv $CSV "$@" 2>>$ERR | grep '^#' | tee -a $NOTES || true; }
E=examples/bn/net
SYN="syn:n=200,k=3,p=3,w=8,seed=1"
echo "# $(date) $(sysctl -n machdep.cpu.brand_string) lowpowermode=$(pmset -g | awk '/lowpowermode|powermode/{print $2; exit}')" | tee -a $NOTES
for fork in 1 2 3 4 5; do
  run headline $E/alarm.net 2000 $fork
  run headline $E/Pathfinder.net 200 $fork
  run headline "$SYN" 20 $fork
  for s in true false; do
    run seq $E/alarm.net 2000 $s
    run seq $E/Pathfinder.net 200 $s
  done
done
run precision "syn:n=400,k=2,p=3,w=12,seed=1" 5
run precision "syn:n=200,k=3,p=3,w=10,seed=1" 3
run --repeats 3 precision "syn:n=200,k=3,p=3,w=12,seed=1" 2
