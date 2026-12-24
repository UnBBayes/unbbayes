#!/bin/sh
# Packs the UnBBayes MCP server as a Claude Desktop extension, target/unbbayes.mcpb (issue #679).
#
#   cd mcp && mvn verify && extension/build.sh
#
# Needs the built server (target/unbbayes-mcp.jar and target/lib) and Node.js for the MCPB tool,
# @anthropic-ai/mcpb, which validates the manifest and writes the zip. The extension holds:
#   manifest.json, icon.png, server/unbbayes-mcp(.cmd), server/unbbayes-mcp.jar, server/lib/*.jar (with unbbayes.learning.jar), server/examples/*.net (the example networks and the gallery's five), GALLERY-README.md
set -eu

MCPB_VERSION=2.1.2
HERE=$(cd "$(dirname "$0")" && pwd)
MCP=$(dirname "$HERE")
TARGET="$MCP/target"
STAGE="$TARGET/extension"

[ -f "$TARGET/unbbayes-mcp.jar" ] && [ -d "$TARGET/lib" ] ||
	{ echo "build.sh: run 'mvn verify' in $MCP first" >&2; exit 1; }

rm -rf "$STAGE"
mkdir -p "$STAGE/server"
cp "$HERE/manifest.json" "$STAGE/"
# the UnBBayes brand mark (logo C), the repo's own 512 px export of unbbayes-mark.svg, so the icon does not depend on the
# desktop app's image (#1273)
cp "$MCP/../src/main/resources/icons/brand/unbbayes-512.png" "$STAGE/icon.png"
cp "$HERE/server/unbbayes-mcp" "$HERE/server/unbbayes-mcp.cmd" "$STAGE/server/"
chmod 755 "$STAGE/server/unbbayes-mcp"
cp "$TARGET/unbbayes-mcp.jar" "$STAGE/server/"
cp -R "$TARGET/lib" "$STAGE/server/lib"
# the published UnBBayes Learning plug-in, for load_data, learn_network and fit_cpts (#1008)
# (assigned first: inside an echo, set -e would not see that it failed)
learning=$("$MCP/../tools/release/mcp/add-learning.sh" "$STAGE/server/lib")
echo "build.sh: UnBBayes Learning $learning"
# a few small example networks, read-only, always available to open (--examples in the manifest)
mkdir -p "$STAGE/server/examples"
for n in asia alarm car_buyer oil-wildcatter ChestClinic; do cp "$MCP/../examples/bn/net/$n.net" "$STAGE/server/examples/"; done
# the gallery's bnlearn networks, so a question about one of them by name opens it (#2287); their attribution goes along
for n in child hailfinder insurance sachs win95pts; do cp "$MCP/../examples/gallery/bnlearn/$n.net" "$STAGE/server/examples/"; done
cp "$MCP/../examples/gallery/bnlearn/README.md" "$STAGE/server/examples/GALLERY-README.md"
# the core warns on every start when lib/plugins is missing (see tools/release/mcp/package.sh). The folder
# holds a note because the .mcpb zip drops an empty folder (#1541)
mkdir -p "$STAGE/server/lib/plugins"
cp "$MCP/../tools/release/mcp/plugins-README.txt" "$STAGE/server/lib/plugins/README.txt"

npx -y "@anthropic-ai/mcpb@$MCPB_VERSION" validate "$STAGE/manifest.json"
npx -y "@anthropic-ai/mcpb@$MCPB_VERSION" pack "$STAGE" "$TARGET/unbbayes.mcpb"
echo "build.sh: wrote $TARGET/unbbayes.mcpb"

# the skill that makes Claude reach for UnBBayes on a probability question (#1778). Skills put their name and description
# in Claude's context at all times, even when a chat app keeps an extension's tools out of sight. Upload this zip in
# Claude Desktop: Settings > Capabilities > Skills.
rm -f "$TARGET/unbbayes-probability-skill.zip"
(cd "$HERE/skill" && zip -qr "$TARGET/unbbayes-probability-skill.zip" unbbayes-probability)
echo "build.sh: wrote $TARGET/unbbayes-probability-skill.zip"
