#!/bin/sh
# Measures the chains of numeric nodes (issue #2803) and writes runs.csv; tables.py prints the tables. About a minute.
# CP: the class path of UnBBayes's core and its libraries, for example "target/classes:$(cat cp.txt)" after
#   mvn -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt
set -e
cd "$(dirname "$0")"
: "${CP:?set CP to the class path of the core}"
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
export CP OUT
javac -encoding UTF-8 -d "$OUT" -cp "$CP" NumericChains.java
for bins in 16 32 64; do for chain in walk steady fine; do echo "$chain $bins"; done; done |
	xargs -P 4 -L 1 sh -c 'java -Djava.awt.headless=true -Xmx1g -cp "$OUT:$CP" NumericChains "$0" "$1" 2>"$OUT/$0-$1.err" | grep "^$0," > "$OUT/$0-$1.csv"'
{ echo "chain,steps,question,bins,seed,probability_error,average_error_in_sd,wide_bin,largest_table,cells_in_cliques"
	cat "$OUT"/*.csv; } > runs.csv
python3 tables.py
