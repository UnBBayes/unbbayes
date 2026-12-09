#!/bin/sh
# Cost of turning off the three static temporaries used by propagation (UnBBayes #816),
# single thread, one JVM per setting. Appends to docs/research/performance/data/other.csv.
set -e
cd "$(dirname "$0")/../.."
CSV=docs/research/performance/data/other.csv
E=examples/bn/net
ERR=target/bench/statics.err
mkdir -p target/bench
for net in "$E/alarm.net 4000" "$E/Pathfinder.net 400" "syn:n=200,k=3,p=3,w=8,seed=1 40"; do
  set -- $net
  for s in true false; do tools/bench/run.sh --csv $CSV seq "$1" "$2" $s 2>>$ERR | grep -v '^#' ; done
done
