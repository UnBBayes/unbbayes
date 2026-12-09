#!/bin/sh
# Sampling, second-order, evaluation, parallel UnBBayes, singleton pollution, exports for Python.
# Writes docs/research/performance/data/other.csv and other-notes.txt. About 10 minutes on an M5 Max.
set -e
cd "$(dirname "$0")/../.."
OUT=docs/research/performance/data
CSV=$OUT/other.csv
NOTES=$OUT/other-notes.txt
echo "network,workload,param,samples,median_ms,min_ms,max_ms,per_unit_us,unit" > $CSV
: > $NOTES
E=examples/bn/net
run() { tools/bench/run.sh --csv $CSV "$@" 2>/dev/null | grep '^#' | tee -a $NOTES; }
# likelihood weighting: UnBBayes sampler vs flat prototype (1 thread and all cores)
run lw $E/asia.net 10000,100000,1000000
run lw $E/alarm.net 10000,100000,1000000
run lw $E/Pathfinder.net 10000,100000
run lw "syn:n=400,k=2,p=3,w=12,seed=1" 10000,100000
# second-order junction tree (100 iterations = the default)
run so src/test/resources/N1N2N3_counts.net 100
run so modules/unbbayes.learning/examples/Chest_Clinic_Learned_Dirichlet.net 100
run so $E/alarm.net 100
run so $E/Pathfinder.net 20
# evaluation on AirID: target TargetType, three evidence nodes
run eval examples/bn/dne/AirID_2009_new3_rnc.net TargetType UHRR_Confusion,ModulationFrequency,PRF 100000
# UnBBayes itself on 8 threads, one network copy each, with and without the static singletons
run par $E/alarm.net 4000 3 8 true
run par $E/alarm.net 4000 3 8 false
run par $E/Pathfinder.net 400 3 8 true
run par $E/Pathfinder.net 400 3 8 false
# static marginalisation buffer after one large table
run pollute $E/alarm.net 2000 24
# exports for tools/bench/gpu_proxy.py
mkdir -p target/bench
run export $E/alarm.net target/bench/alarm.json 4096 3
run export $E/Pathfinder.net target/bench/Pathfinder.json 4096 3
run export "syn:n=200,k=2,p=3,w=8,seed=1" target/bench/syn200k2w8.json 4096 3
run export "syn:n=200,k=3,p=3,w=8,seed=1" target/bench/syn200k3w8.json 1024 3
