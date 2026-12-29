#!/bin/bash
# Every point of the study with today's code, one JVM each (runs.csv has two sets, see tables.py); writes runs.csv's columns to the file given as the first argument.
# It takes about an hour, up to 10 GB of memory, and is best run on an idle machine.
here="$(cd "$(dirname "$0")" && pwd)"
out="${1:?output file}"
head -1 "$here/runs.csv" > "$out"
point() { # repeats, then run.sh's arguments
	local k=$1; shift
	for _ in $(seq "$k"); do echo "timed,$("$here/run.sh" "$@" warm)" | tee -a "$out"; done
}
for n in 2 4 8 12 16 20 24; do
	for arm in default noisymax chain; do
		k=3; [ $n -ge 20 ] && [ $arm != chain ] && k=1
		point $k or $arm $((n == 2 ? 3 : n)) # or.ubf has three parents built in
		point $k procurement $arm $n
	done
done
for n in 2 3 4 5; do for arm in default noisymax; do point $((n < 5 ? 3 : 1)) startrek $arm $n; done; done
XMX=10g point 1 startrek default 6
for n in 2 3 4 5 6 8 12 16 20 24; do for arm in chain chain-restarts; do point 3 startrek $arm $n; done; done
# the chains that the engine builds itself (#2593)
for n in 3 8 16 20 24 100; do point 3 or script $n; done
for n in 2 8 16 20 24 100; do point 3 procurement script $n; done
for n in 2 3 4 5 6 12 24; do point 3 startrek script $n; done
