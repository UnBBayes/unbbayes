#!/usr/bin/env bash
# Installs the core and the MCP module that web/server is built against, into the local Maven repository.
#
# The versions are the ones web/server/pom.xml names (unbbayes.version, unbbayes.mcp.version):
#   - a -SNAPSHOT (main): built from this checkout, as before;
#   - a release (a web release branch, versioning.md section 8): built from its release tag, v<core> and
#     mcp-v<mcp>, because those releases are on GitHub, not on Maven Central.
# If web/pins.env exists (release branches), it pins each tag to its commit (CORE_SHA, MCP_SHA), because a
# tag can move; the build fails if a tag points elsewhere. web/Dockerfile carries the same values and
# this script fails if they differ.
# Usage: tools/release/web/install-pinned.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."
pom=web/server/pom.xml
prop() { sed -n "s#.*<$1>\(.*\)</$1>.*#\1#p" "$pom" | head -n 1; }
core=$(prop unbbayes.version); mcp=$(prop unbbayes.mcp.version)
[ -n "$core" ] && [ -n "$mcp" ] || { echo "::error::no unbbayes.version / unbbayes.mcp.version in $pom" >&2; exit 1; }
[ -f web/pins.env ] && . web/pins.env

# the same pins in the Dockerfile as in pins.env
if [ -f web/pins.env ]; then
  for k in CORE_SHA MCP_SHA; do
    d=$(sed -n "s/^ARG $k=//p" web/Dockerfile | head -n 1)
    [ "$d" = "${!k}" ] || { echo "::error::web/Dockerfile $k ($d) differs from web/pins.env (${!k})" >&2; exit 1; }
  done
fi

# fetch <tag> <sha-or-empty> <dir>: a checkout of the tag, verified against its pinned commit
fetch() {
  local tag=$1 sha=$2 dir=$3
  rm -rf "$dir"; mkdir -p "$(dirname "$dir")"
  git clone --quiet --depth 1 --branch "$tag" https://github.com/UnBBayes/unbbayes.git "$dir"
  local got; got=$(git -C "$dir" rev-parse HEAD)
  if [ -n "$sha" ] && [ "$got" != "$sha" ]; then
    echo "::error::$tag is $got but web/pins.env pins $sha" >&2; exit 1
  fi
  echo "$tag at $got"
}

case "$core" in
  *-SNAPSHOT) mvn -B -q -DskipTests install ;;
  *) fetch "v$core" "${CORE_SHA:-}" .pinned/core; mvn -B -q -DskipTests install -f .pinned/core/pom.xml ;;
esac
case "$mcp" in
  *-SNAPSHOT) mvn -B -q -DskipTests install -f mcp/pom.xml ;;
  *) fetch "mcp-v$mcp" "${MCP_SHA:-}" .pinned/mcp; mvn -B -q -DskipTests install -f .pinned/mcp/mcp/pom.xml ;;
esac
