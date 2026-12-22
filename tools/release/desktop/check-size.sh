#!/bin/sh
# Size check of the desktop app archives (issue #1785, release desktop-zero-install): keeps the download
# reasonable.
#
#   tools/release/desktop/check-size.sh <archive> [<archive> ...]
#
# For each archive it prints the size, then, for a zip, how much each part of the app takes in it, largest
# first: the Java runtime, the plug-ins, the examples, the libraries (lib/), the UnBBayes jar, and the rest
# (launcher, README, LICENSE). It also prints the five largest plug-ins, since they are the part that grows
# most. It fails (exit 1) if any archive is over the limit, after it has printed every archive, so one run
# shows all of them.
#
# The limit is 150 MB, counted as MiB: 150 x 1024 x 1024 = 157,286,400 bytes, the unit `du -h` and package.sh
# print. MAX_BYTES overrides it (the tests use a small one).
#
# Called from desktop-packages.yml (#1783), in the package job right after the app is built, on all four
# runners. It needs only sh, wc, awk, sort and unzip, so it runs in Git Bash on Windows too (no stat -c).
#
# Exit status: 0 all archives within the limit; 1 one or more over it; 2 a usage error or a missing archive.
set -eu

LIMIT_MIB=150
MAX_BYTES=${MAX_BYTES:-$((LIMIT_MIB * 1024 * 1024))}

die() {
	echo "check-size.sh: $*" >&2
	exit 2
}

# Prints a byte count as MiB with one decimal (157286400 -> 150.0).
mib() {
	awk -v b="$1" 'BEGIN { printf "%.1f", b / 1048576 }'
}

# Prints "<compressed bytes> <part>" lines for the zip $1, one per part, largest first. The part of an entry
# comes from its path in the app image, which differs per platform:
#   macOS    <top>/UnBBayes.app/Contents/{runtime,app/...}
#   Linux    <top>/UnBBayes/lib/{runtime,app/...}
#   Windows  <top>/UnBBayes/{runtime,app/...}
# so a path segment decides it: "runtime" anywhere, or the folder right after "app".
# `unzip -v` lists each entry as: length, method, compressed size, ratio, date, time, CRC, name; an entry
# line is one with a number first and a ratio (NN%) fourth, which skips the header and the totals line.
parts() {
	unzip -v "$1" | awk '
		$1 ~ /^[0-9]+$/ && $4 ~ /%$/ && NF >= 8 {
			size = $3
			name = $8
			for (i = 9; i <= NF; i++) name = name " " $i
			n = split(name, seg, "/")
			part = "other (launcher, README, LICENSE)"
			for (i = 1; i <= n; i++) {
				if (seg[i] == "runtime") { part = "Java runtime"; break }
				if (seg[i] == "app" && i < n) {
					if (seg[i + 1] == "plugins") part = "plug-ins"
					else if (seg[i + 1] == "examples") part = "examples"
					else if (seg[i + 1] == "lib") part = "libraries (lib/)"
					else if (seg[i + 1] ~ /^unbbayes-.*\.jar$/) part = "UnBBayes jar"
					break
				}
			}
			total[part] += size
		}
		END { for (p in total) print total[p], p }
	' | sort -rn
}

# Prints "<compressed bytes> <plug-in folder>" for the five largest plug-ins of the zip $1.
plugins() {
	unzip -v "$1" | awk '
		$1 ~ /^[0-9]+$/ && $4 ~ /%$/ && NF >= 8 {
			name = $8
			for (i = 9; i <= NF; i++) name = name " " $i
			n = split(name, seg, "/")
			for (i = 1; i < n - 1; i++)
				if (seg[i] == "app" && seg[i + 1] == "plugins") { total[seg[i + 2]] += $3; break }
		}
		END { for (p in total) print total[p], p }
	' | sort -rn | head -n 5
}

[ $# -ge 1 ] || die "usage: check-size.sh <archive> [<archive> ...]"
for f in "$@"; do
	[ -f "$f" ] || die "no archive $f"
done

over=0
for f in "$@"; do
	# wc -c works the same on macOS, Linux and Git Bash; tr drops the padding macOS puts before the number
	bytes=$(wc -c <"$f" | tr -d ' ')
	if [ "$bytes" -gt "$MAX_BYTES" ]; then
		verdict="OVER the limit of $(mib "$MAX_BYTES") MiB"
		over=1
	else
		verdict="within the limit of $(mib "$MAX_BYTES") MiB"
	fi
	echo "$(basename "$f"): $(mib "$bytes") MiB ($bytes bytes), $verdict"
	case "$f" in
	*.zip)
		echo "  parts, compressed, largest first:"
		parts "$f" | while read -r size part; do
			printf '    %8s MiB  %s\n' "$(mib "$size")" "$part"
		done
		top=$(plugins "$f")
		if [ -n "$top" ]; then
			echo "  largest plug-ins:"
			echo "$top" | while read -r size name; do
				printf '    %8s MiB  %s\n' "$(mib "$size")" "$name"
			done
		fi
		;;
	esac
done

if [ "$over" = 1 ]; then
	echo "check-size.sh: an archive is over $(mib "$MAX_BYTES") MiB (#1785): shrink the largest parts above" >&2
	exit 1
fi
