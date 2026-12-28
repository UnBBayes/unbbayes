#!/usr/bin/env bash
# The learning benchmark in one command (issue #828).
#
#   modules/unbbayes.learning/bench/run.sh [options]
#
# Builds the Learning plug-in, loads the networks (Sachs, Child and Insurance are bundled in the
# plug-in; Asia and Alarm are downloaded, --download true; all checked by SHA-256), samples the data,
# runs the pgmpy baselines (if a Python with pgmpy is available) and the R bnlearn baselines
# (if Rscript and bnlearn are installed), runs the UnBBayes learners, and writes
#   docs/developer/learning-benchmark-results.md   (results tables)
#   docs/developer/learning-benchmark-results.csv  (one row per run)
# Options go to LearningBenchmark (e.g. --networks asia --sizes 100,1000 --seeds 1 --timeout 300).
# Environment:
#   BENCH_WORK    work folder (default bench/work: networks, data, external results)
#   BENCH_OUT     folder of the two result files (default docs/developer)
#   BENCH_PYTHON  Python with pgmpy (default bench/.venv/bin/python, created by setup-python.sh)
#   BENCH_SKIP    comma-separated: pgmpy, bnlearn, unbbayes (skip those learners)
set -euo pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
MODULE=$(dirname "$HERE")
ROOT=$(cd "$MODULE/../.." && pwd)
WORK=${BENCH_WORK:-$HERE/work}
OUT=${BENCH_OUT:-$ROOT/docs/developer}
PYTHON=${BENCH_PYTHON:-$HERE/.venv/bin/python}
SKIP=",${BENCH_SKIP:-},"
TIMEOUT=600
args=("$@")
for ((i = 0; i < ${#args[@]}; i++)); do
  if [[ ${args[$i]} == --timeout ]]; then TIMEOUT=${args[$((i + 1))]}; fi
done
mkdir -p "$WORK" "$OUT"

echo "== building the Learning plug-in" >&2
(cd "$MODULE" && mvn -q -DskipTests compile dependency:build-classpath -Dmdep.outputFile="$WORK/classpath.txt")
CP="$MODULE/target/classes:$(cat "$WORK/classpath.txt")"
bench() { java -Xmx4g -cp "$CP" unbbayes.learning.bench.LearningBenchmark "$@"; }

echo "== sampling data" >&2
bench sample --work "$WORK" --download true "$@"

notes=()
if [[ $SKIP != *,pgmpy,* ]]; then
  if [[ -x $PYTHON ]] && "$PYTHON" -c 'import pgmpy' 2>/dev/null; then
    echo "== pgmpy baselines" >&2
    "$PYTHON" "$HERE/baselines_pgmpy.py" "$WORK" --timeout "$TIMEOUT"
    notes+=("pgmpy $("$PYTHON" -c 'import pgmpy; print(pgmpy.__version__)' 2>/dev/null)")
  else
    echo "== pgmpy not found ($PYTHON): skipping; run bench/setup-python.sh" >&2
  fi
fi
if [[ $SKIP != *,bnlearn,* ]]; then
  if command -v Rscript >/dev/null && Rscript -e 'library(bnlearn)' >/dev/null 2>&1; then
    echo "== bnlearn baselines" >&2
    Rscript "$HERE/baselines_bnlearn.R" "$WORK"
    notes+=("R bnlearn $(Rscript -e 'cat(as.character(packageVersion("bnlearn")))')")
  else
    echo "== R bnlearn not found: skipping" >&2
  fi
fi

learners=()
if [[ $SKIP == *,unbbayes,* ]]; then learners=(--learners none); fi
java_version=$(java -version 2>&1 | grep -v 'Picked up' | head -1)
preface="Run on $(date +%Y-%m-%d) with $(uname -sm), $(getconf _NPROCESSORS_ONLN 2>/dev/null || echo '?') cores, ${java_version}"
if ((${#notes[@]})); then preface+="; $(IFS=,; echo "${notes[*]}" | sed 's/,/, /g')"; fi
preface+=". Time limit ${TIMEOUT} s per run."

echo "== UnBBayes learners and scoring" >&2
bench run --work "$WORK" --download true "${learners[@]}" "$@" --preface "$preface" \
  --csv "$OUT/learning-benchmark-results.csv" --markdown "$OUT/learning-benchmark-results.md"
