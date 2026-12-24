#!/bin/sh
# Puts the published UnBBayes Learning plug-in into a download's lib folder, as lib/unbbayes.learning.jar, and prints
# its version (issue #1008). unbbayes-mcp.jar names that file in its manifest's Class-Path, so the server offers
# load_data, learn_network and fit_cpts when the file is there and starts without them when it is not.
#
#   tools/release/mcp/add-learning.sh <lib folder>
#
# package.sh and mcp/extension/build.sh both call it, so every download carries the same plug-in: the one pinned, with
# its SHA-256, in learning.txt. The download is kept in mcp/target/learning and reused.
set -eu

[ $# -eq 1 ] && [ -d "$1" ] || { echo "usage: add-learning.sh <lib folder>" >&2; exit 2; }
HERE=$(cd "$(dirname "$0")" && pwd)

jar=$("$HERE/fetch-learning.sh" "$HERE/../../../mcp/target/learning")
cp "$jar" "$1/unbbayes.learning.jar"
version=${jar##*/unbbayes.learning-}
echo "${version%.jar}"
