#!/bin/sh
# Checks an unpacked MCP server download the way an MCP client uses it (issue #739): starts its
# launcher, speaks MCP over stdin/stdout, and checks the answers to initialize, tools/list,
# open_network (asia.net) and query (P(T = yes | A = yes) = 0.05 to 6 places, as in McpServerIT). Then it builds the
# MCP tutorial's step 9 (a disease and its test, with ranges) and checks bounds: 0.050686 to 0.392562 (#2935).
# Last, it learns from 20 rows with the Learning plug-in that every download carries (#1008): learn_network must find the
# arc Cause -> Effect, and the tables must have the rows' own numbers: with one case added per state, 8 of the 10 rows
# with Cause = yes give P(Effect = yes | Cause = yes) = 9/12, and 1 of the 10 with Cause = no gives 2/12.
#
#   tools/release/mcp/smoke-test.sh <unpacked folder> [--no-system-java]
#
# --no-system-java runs the launcher with a PATH of only the system folders, an empty HOME and
# without JAVA_HOME or UNBBAYES_JAVA, to prove that a jlink bundle uses its own runtime. It can't
# hide a java in /usr/bin, so it also has the JVM print its settings (JDK_JAVA_OPTIONS, read by
# every java launcher since JDK 9) and checks that java.home is the bundle's runtime folder.
set -eu

[ $# -ge 1 ] || { echo "usage: smoke-test.sh <unpacked folder> [--no-system-java]" >&2; exit 2; }
DIR=$(cd "$1" && pwd)
HERE=$(cd "$(dirname "$0")" && pwd)
NETWORKS="$HERE/../../../examples/bn/net"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

fail() {
	echo "smoke-test: FAIL: $*" >&2
	echo "--- stdout" >&2; cat "$WORK/out" >&2 || true
	echo "--- stderr" >&2; cat "$WORK/err" >&2 || true
	exit 1
}

# the system folders: what PATH keeps with --no-system-java (on Windows, Git Bash's and cmd's)
case "$(uname -s)" in
MINGW* | MSYS* | CYGWIN*)
	launcher="$DIR/unbbayes-mcp.cmd"; root=$(cygpath -w "$NETWORKS")
	system_path="/usr/bin:/bin:$(cygpath -u "${SYSTEMROOT:-C:\\Windows}")/System32" ;;
*) launcher="$DIR/unbbayes-mcp"; root=$NETWORKS; system_path=/usr/bin:/bin ;;
esac

# The requests, one JSON-RPC message per line. The server answers them in order and stops when
# stdin closes.
cat > "$WORK/in" <<'EOF'
{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"smoke-test","version":"1"}}}
{"jsonrpc":"2.0","method":"notifications/initialized"}
{"jsonrpc":"2.0","id":2,"method":"tools/list"}
{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"open_network","arguments":{"path":"asia.net"}}}
{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"query","arguments":{"evidence":{"A":"yes"},"targets":["T"]}}}
{"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"new_network","arguments":{"name":"DiseaseTest"}}}
{"jsonrpc":"2.0","id":6,"method":"tools/call","params":{"name":"add_node","arguments":{"name":"Disease","states":["yes","no"]}}}
{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"add_node","arguments":{"name":"Test","states":["positive","negative"]}}}
{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"add_edge","arguments":{"from":"Disease","to":"Test"}}}
{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{"name":"set_cpt","arguments":{"node":"Disease","probabilities":[0.01,0.99],"source":"literature","reference":"prevalence study","range":[0.005,0.02]}}}
{"jsonrpc":"2.0","id":10,"method":"tools/call","params":{"name":"set_cpt","arguments":{"node":"Test","source":"literature","reference":"test accuracy study","rows":[{"given":{"Disease":"yes"},"probabilities":[0.9,0.1],"range":[0.85,0.95]},{"given":{"Disease":"no"},"probabilities":[0.05,0.95],"range":[0.03,0.08]}]}}}
{"jsonrpc":"2.0","id":11,"method":"tools/call","params":{"name":"set_evidence","arguments":{"evidence":{"Test":"positive"}}}}
{"jsonrpc":"2.0","id":12,"method":"tools/call","params":{"name":"bounds","arguments":{"node":"Disease"}}}
{"jsonrpc":"2.0","id":13,"method":"tools/call","params":{"name":"new_network","arguments":{"name":"Learned"}}}
{"jsonrpc":"2.0","id":14,"method":"tools/call","params":{"name":"load_data","arguments":{"columns":["Cause","Effect"],"rows":[["yes","yes"],["yes","yes"],["yes","yes"],["yes","yes"],["yes","yes"],["yes","yes"],["yes","yes"],["yes","yes"],["yes","no"],["yes","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","no"],["no","yes"]]}}}
{"jsonrpc":"2.0","id":15,"method":"tools/call","params":{"name":"learn_network","arguments":{"order":["Cause","Effect"]}}}
{"jsonrpc":"2.0","id":16,"method":"tools/call","params":{"name":"query","arguments":{"evidence":{"Cause":"yes"},"targets":["Effect"]}}}
{"jsonrpc":"2.0","id":17,"method":"tools/call","params":{"name":"fit_cpts","arguments":{}}}
{"jsonrpc":"2.0","id":18,"method":"tools/call","params":{"name":"get_cpt","arguments":{"node":"Effect"}}}
EOF

if [ "${2:-}" = "--no-system-java" ]; then
	[ -x "$DIR/runtime/bin/java" ] || [ -f "$DIR/runtime/bin/java.exe" ] || fail "no runtime/bin/java in $DIR"
	mkdir "$WORK/home"
	run() {
		env -u JAVA_HOME -u UNBBAYES_JAVA PATH="$system_path" HOME="$WORK/home" \
			JDK_JAVA_OPTIONS=-XshowSettings:properties "$@"
	}
else
	run() { "$@"; }
fi
# Run from an empty folder, as an MCP client does: the core looks for lib/plugins relative to where it was
# started when it is not told, so from a source checkout the check below could never fail (#1541).
cd "$WORK"
if [ "${launcher%.cmd}" != "$launcher" ]; then
	run cmd //c "$(cygpath -w "$launcher")" --root "$root" < "$WORK/in" > "$WORK/out" 2> "$WORK/err" || fail "launcher exited with $?"
else
	run "$launcher" --root "$root" < "$WORK/in" > "$WORK/out" 2> "$WORK/err" || fail "launcher exited with $?"
fi
tr -d '\r' < "$WORK/out" > "$WORK/out.lf" && mv "$WORK/out.lf" "$WORK/out"

# the core warns on every start when lib/plugins is missing; a package must carry the folder (#1541)
! grep -q 'plug-in folder not found' "$WORK/err" || fail "the core did not find lib/plugins: the package lost the folder"
# and nothing else warns: the note in lib/plugins must not make the core complain about a stray file. The only
# stderr lines allowed besides the server's own are log4j's two setup warnings (no appender configured).
! grep -v '^log4j:WARN' "$WORK/err" | grep -q '\[WARNING\]' || fail "the core printed a warning on start"

# one answer per request (stdout is only the protocol)
[ "$(grep -c '"jsonrpc"' "$WORK/out")" -eq 18 ] || fail "expected 18 JSON-RPC answers"
grep '"id":1' "$WORK/out" | grep -q '"serverInfo"' || fail "initialize: no serverInfo"
grep '"id":2' "$WORK/out" | grep -q '"name":"open_network"' || fail "tools/list: no open_network"
grep '"id":2' "$WORK/out" | grep -q '"name":"query"' || fail "tools/list: no query"
grep '"id":3' "$WORK/out" | grep -q '"isError":false' || fail "open_network asia.net failed"
grep '"id":4' "$WORK/out" | grep -q '"isError":false' || fail "query failed"
grep '"id":4' "$WORK/out" | grep -Eq '"probabilities":\[0\.05(0{5}[0-9]*)?,' || fail "query: P(T = yes | A = yes) is not 0.05"
for id in 5 6 7 8 9 10 11; do
	grep "\"id\":$id," "$WORK/out" | grep -q '"isError":false' || fail "building the network with ranges failed at request $id"
done
grep '"id":12' "$WORK/out" | grep -q '"isError":false' || fail "bounds failed"
grep '"id":12' "$WORK/out" | grep -Eq '"lower":\[0\.05068[0-9]*,' || fail "bounds: the lowest P(Disease = yes) is not 0.050686"
grep '"id":12' "$WORK/out" | grep -Eq '"upper":\[0\.39256[0-9]*,' || fail "bounds: the highest P(Disease = yes) is not 0.392562"
[ -f "$DIR/lib/unbbayes.learning.jar" ] || fail "no lib/unbbayes.learning.jar: the package lacks the Learning plug-in"
for tool in load_data learn_network fit_cpts; do
	grep '"id":2,' "$WORK/out" | grep -q "\"name\":\"$tool\"" || fail "tools/list: no $tool, so the server did not find the Learning plug-in"
done
for id in 13 14 15 16 17 18; do
	grep "\"id\":$id," "$WORK/out" | grep -q '"isError":false' || fail "learning from data failed at request $id"
done
grep '"id":15,' "$WORK/out" | grep -q '"arcs":\[\["Cause","Effect"\]\]' || fail "learn_network: the arc is not Cause -> Effect"
grep '"id":16,' "$WORK/out" | grep -Eq '"probabilities":\[0\.75(0{4}[0-9]*)?,' || fail "learn_network: P(Effect = yes | Cause = yes) is not 0.75"
grep '"id":18,' "$WORK/out" | grep -Eq '"probabilities":\[0\.1666[67][0-9]*,' || fail "fit_cpts: P(Effect = yes | Cause = no) is not 0.1667"
if [ "${2:-}" = "--no-system-java" ]; then
	grep 'java.home = ' "$WORK/err" | tr -d '\r' | grep -Eq 'runtime$' ||
		fail "the server did not run on the bundle's runtime ($(grep 'java.home = ' "$WORK/err"))"
fi
# a Java agent that cannot load (JAVA_TOOL_OPTIONS) must be named by the launcher, not reported as "no Java 17" (#1597)
if [ "${launcher%.cmd}" = "$launcher" ]; then
	if JAVA_TOOL_OPTIONS="-javaagent:$WORK/no-such-agent.jar" run "$launcher" --root "$root" < /dev/null > "$WORK/out2" 2> "$WORK/err2"; then
		fail "a broken Java agent in JAVA_TOOL_OPTIONS did not stop the launcher"
	fi
	grep -q 'JAVA_TOOL_OPTIONS' "$WORK/err2" || fail "the launcher did not name JAVA_TOOL_OPTIONS for a broken agent ($(head -c 300 "$WORK/err2"))"
	grep -q 'no Java 17' "$WORK/err2" && fail "a broken agent was reported as 'no Java 17'"
fi
echo "smoke-test: OK ($launcher: initialize, tools/list ($(grep '"id":2' "$WORK/out" | grep -o '"inputSchema"' | wc -l | tr -d ' ') tools), open_network, query, bounds, learning from data)"
