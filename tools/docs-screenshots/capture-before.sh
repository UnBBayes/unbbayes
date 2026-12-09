#!/usr/bin/env bash
# "Before" screenshots from an old commit, for before/after comparisons (#406).
#
# Usage, from the repository root:
#   tools/docs-screenshots/capture-before.sh <Scenario> <network-file> <docs-image-folder> [en|pt] [commit]
#   e.g. tools/docs-screenshots/capture-before.sh NewsPostShots examples/bn/net/asia.net \
#          "$SITE/public/news/2026-12-new-editor/before"   ($SITE: a checkout of UnBBayes/unbbayes.github.io)
# The commit defaults to eeaad58b0, the code as imported from SVN (4.22.18). It is checked out as a
# detached worktree in target/before-<commit> (reused on later runs), built there, and driven by the
# scenario from this folder, so the scenario must only use API the old code already had.
# Old builds have no dark theme: this writes <folder>/light/*.png only.
set -eo pipefail
SCENARIO="${1:?scenario class}"; NET="${2:?network file}"; OUT="${3:?image folder}"; LANG_ARG="${4:-en}"
COMMIT="${5:-eeaad58b0}"
HERE="$(cd "$(dirname "$0")" && pwd)"; REPO="$(cd "$HERE/../.." && pwd)"
OLD="$REPO/target/before-$COMMIT"
if [ ! -d "$OLD" ]; then
	git -C "$REPO" worktree add --detach "$OLD" "$COMMIT"
fi
UNBBAYES_SRC="$OLD" THEMES=light "$HERE/capture.sh" "$SCENARIO" "$NET" "$OUT" "$LANG_ARG"
