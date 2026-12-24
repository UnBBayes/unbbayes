#!/usr/bin/env bash
# Checks that plug-in ZIPs link against a released core: every class, method and field their code names is there
# (issue #2335; LinkCheck.java). Users install a plug-in on a released core, so trying it on main's core is not enough:
# SBN 0.2.0 worked there and didn't start on 4.49.0, which lacked a library (#2334).
#
# Usage, from anywhere:
#   tools/plugin-check/check-released-core.sh 4.50.0 <plug-in zip>...           # downloads that release's core ZIP once
#   tools/plugin-check/check-released-core.sh unbbayes-4.50.0.zip <plug-in zip>...
#   tools/plugin-check/check-released-core.sh --release-branch                  # the ZIPs just built, see below
#
# Give the ZIPs of the plug-ins that a plug-in imports too. Exits 1 if one doesn't link.
#
# --release-branch checks each module's ZIP that has a final version (no -SNAPSHOT) against the released core it
# targets: unbbayes.core.release in its pom, else the newest release. On a core release branch, whose own version is
# final, that is the core just built. check-plugins.sh runs it on release/* branches and their pull requests.
set -eo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
CACHE="$ROOT/target/released-core"
RELEASES="${RELEASES_URL:-https://github.com/UnBBayes/unbbayes/releases}"
die() { echo "check-released-core.sh: $*" >&2; exit 2; }

# sha256 <file>
sha256() { if command -v sha256sum > /dev/null; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d ' ' -f 1; }

# download <version> <asset> <file>. The file decides, not curl's exit code: macOS' curl 8.14 exits 0 on some failures with --retry
download() {
	rm -f "$3"
	curl -fsSL --retry 3 -o "$3" "$RELEASES/download/v$1/$2" || rm -f "$3"
	[ -s "$3" ] || die "no $2 on the release v$1"
}

# core_zip <version or ZIP>: prints the path of the ZIP; a version is downloaded once and checked against its SHA256SUMS.txt
core_zip() {
	case "$1" in *.zip) [ -f "$1" ] || die "no file $1"; echo "$1"; return ;; esac
	local name="unbbayes-$1.zip" want
	mkdir -p "$CACHE"
	if [ ! -f "$CACHE/$name" ]; then
		download "$1" "$name" "$CACHE/$name.part"
		download "$1" SHA256SUMS.txt "$CACHE/$name.sums"
		want="$(awk -v n="$name" '$2 == n || $2 == "*" n { print $1 }' "$CACHE/$name.sums")"
		[ -n "$want" ] && [ "$(sha256 "$CACHE/$name.part")" = "$want" ] || die "$name is not the file its SHA256SUMS.txt names"
		mv "$CACHE/$name.part" "$CACHE/$name"
	fi
	echo "$CACHE/$name"
}

# LINK_CHECK_CLASSES: a folder with LinkCheck compiled, so that its tests don't compile it at every run
link_check() {
	if [ -n "$LINK_CHECK_CLASSES" ]; then java -cp "$LINK_CHECK_CLASSES" LinkCheck "$@"; else java "$ROOT/tools/plugin-check/LinkCheck.java" "$@"; fi
}

# the first <name>...</name> of a pom, without its parent's
from_pom() { [ -f "$2" ] && sed '/<parent>/,/<\/parent>/d' "$2" | sed -n "s:.*<$1>\(.*\)</$1>.*:\1:p" | head -1; }

if [ "$1" != "--release-branch" ]; then
	[ $# -ge 2 ] || { sed -n '/^# Usage/,/^# Give/p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 2; }
	zip="$(core_zip "$1")" || exit 2
	shift
	link_check "$zip" "$@"
	exit
fi

cd "$ROOT"
own="$(from_pom version pom.xml)"
newest=""
all=(); final=(); cores=()
for m in $(sed -n 's:.*<module>\(.*\)</module>.*:\1:p' modules/pom.xml); do
	for zip in "modules/$m"/target/*-dist.zip; do
		[ -f "$zip" ] || continue
		all+=("$zip")
		case "$zip" in *-SNAPSHOT-dist.zip) continue ;; esac
		case "$own" in
			*-SNAPSHOT)
				core="$(from_pom unbbayes.core.release "modules/$m/pom.xml" || true)"
				[ -n "$core" ] || core="$(from_pom unbbayes.core.release "$(dirname "modules/$m")/pom.xml" || true)"
				if [ -z "$core" ]; then
					if [ -z "$newest" ]; then
						newest="$(curl -fsS -o /dev/null -w '%{redirect_url}' "$RELEASES/latest" | sed -n 's:.*/tag/v\([0-9.]*\)$:\1:p')"
						[ -n "$newest" ] || die "cannot tell the newest release from $RELEASES/latest"
					fi
					core="$newest"
				fi ;;
			*) core="target/unbbayes-$own-dist.zip" ;;
		esac
		final+=("$zip"); cores+=("$core")
	done
done
if [ ${#final[@]} -eq 0 ]; then
	echo "check-released-core.sh: no module has a final version here, nothing to check"
	exit 0
fi
failed=0
for core in $(printf '%s\n' "${cores[@]}" | sort -u); do
	zips=()
	for i in "${!final[@]}"; do [ "${cores[$i]}" = "$core" ] && zips+=("${final[$i]}"); done
	echo "== Final plug-ins against the released core they target: $core"
	zip="$(core_zip "$core")" || exit 2
	# the other ZIPs are there only for what a final one imports
	others=()
	for z in "${all[@]}"; do case " ${zips[*]} " in *" $z "*) ;; *) others+=("$z") ;; esac; done
	link_check "$zip" "${zips[@]}" --imports ${others[@]+"${others[@]}"} || failed=1
done
exit $failed
