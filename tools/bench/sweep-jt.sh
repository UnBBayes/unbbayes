#!/bin/sh
# Junction-tree sweep: UnBBayes (public API) vs the flat prototype, sequential and parallel.
# Writes docs/research/performance/data/jt.csv and jt-notes.txt. About 10 minutes on an M5 Max.
set -e
cd "$(dirname "$0")/../.."
OUT=docs/research/performance/data
CSV=$OUT/jt.csv
NOTES=$OUT/jt-notes.txt
echo "network,workload,param,samples,median_ms,min_ms,max_ms,per_unit_us,unit" > $CSV
: > $NOTES
E=examples/bn/net
run() { tools/bench/run.sh --csv $CSV "$@" 2>/dev/null | grep '^#' | tee -a $NOTES; }
for spec in "$E/asia.net 2000" "$E/alarm.net 2000" "$E/mildew3.net 2000" "examples/bn/dne/AirID_2009_new3_rnc.net 2000" \
            "syn:n=100,k=2,p=3,w=6,seed=1 2000" "syn:n=200,k=2,p=3,w=8,seed=1 1000" "$E/Pathfinder.net 400" \
            "syn:n=400,k=2,p=3,w=12,seed=1 100" "syn:n=200,k=3,p=3,w=8,seed=1 40" "syn:n=200,k=3,p=3,w=10,seed=1 10"; do
  set -- $spec
  run jt "$1" "$2" 3
  run flat "$1" "$2" 3
done
run --repeats 3 jt "syn:n=200,k=3,p=3,w=12,seed=1" 1 3
run --repeats 3 flat "syn:n=200,k=3,p=3,w=12,seed=1" 2 3
