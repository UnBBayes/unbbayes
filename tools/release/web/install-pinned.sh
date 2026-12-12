#!/usr/bin/env bash
# Installs the core and the MCP module that web/server is built against, into the local Maven repository.
#
# The versions are the ones web/server/pom.xml names (unbbayes.version, unbbayes.mcp.version):
#   - a -SNAPSHOT (main), or the version this checkout itself is (a core or MCP release branch before its
#     tag exists): built from this checkout;
#   - any other release (a web release branch, versioning.md section 8): built from its release tag,
#     v<core> and mcp-v<mcp>, because those releases are on GitHub, not on Maven Central.
# If web/pins.env exists (release branches), it pins each tag to its commit (CORE_SHA, MCP_SHA), because a
# tag can move; the build fails if a tag points elsewhere. web/Dockerfile carries the same values and
# this script fails if they differ.
# Set INSTALL_PINNED_DRY_RUN=1 to print where each comes from and stop (tools/release/web/test-install-pinned.sh).
# Usage: tools/release/web/install-pinned.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."
pom=${WEB_POM:-web/server/pom.xml}

# xml <file> <what>: "prop:<name>" reads <properties>/<name>; "version" the project's own <version>
# (only those elements: not a dependency's version, not a comment's text)
xml() {
  python3 - "$1" "$2" <<'PYEOF'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
ns = root.tag[:root.tag.index('}') + 1] if root.tag.startswith('{') else ''
what = sys.argv[2]
if what == 'version':
    e = root.find(ns + 'version')
else:
    props = root.find(ns + 'properties')
    e = props.find(ns + what.split(':', 1)[1]) if props is not None else None
print(e.text.strip() if e is not None and e.text else '')
PYEOF
}

core=$(xml "$pom" prop:unbbayes.version); mcp=$(xml "$pom" prop:unbbayes.mcp.version)
[ -n "$core" ] && [ -n "$mcp" ] || { echo "::error::no unbbayes.version / unbbayes.mcp.version in $pom" >&2; exit 1; }
own_core=$(xml "${OWN_CORE_POM:-pom.xml}" version); own_mcp=$(xml "${OWN_MCP_POM:-mcp/pom.xml}" version)
[ -f web/pins.env ] && . web/pins.env

# the same pins in the Dockerfile as in pins.env
if [ -f web/pins.env ]; then
  for k in CORE_SHA MCP_SHA; do
    d=$(sed -n "s/^ARG $k=//p" web/Dockerfile | head -n 1)
    [ "$d" = "${!k}" ] || { echo "::error::web/Dockerfile $k ($d) differs from web/pins.env (${!k})" >&2; exit 1; }
  done
fi

# decide <pinned> <this checkout's own version>: build from the checkout when it IS the pinned version
# (or a -SNAPSHOT), otherwise from the release tag
decide() { if [ "$1" = "$2" ] || [[ "$1" == *-SNAPSHOT ]]; then echo checkout; else echo tag; fi; }
core_from=$(decide "$core" "$own_core"); mcp_from=$(decide "$mcp" "$own_mcp")
echo "core $core: from the $core_from; MCP $mcp: from the $mcp_from"
[ "${INSTALL_PINNED_DRY_RUN:-}" = 1 ] && exit 0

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

if [ "$core_from" = checkout ]; then mvn -B -q -DskipTests install
else fetch "v$core" "${CORE_SHA:-}" .pinned/core; mvn -B -q -DskipTests install -f .pinned/core/pom.xml; fi
if [ "$mcp_from" = checkout ]; then mvn -B -q -DskipTests install -f mcp/pom.xml
else fetch "mcp-v$mcp" "${MCP_SHA:-}" .pinned/mcp; mvn -B -q -DskipTests install -f .pinned/mcp/mcp/pom.xml; fi
