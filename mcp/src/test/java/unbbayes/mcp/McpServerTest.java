package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** The JSON-RPC 2.0 / MCP message handling, in process. */
public class McpServerTest {

	private final McpServer server = new McpServer(
			new McpTools(new NetworkFacade(ServerConfig.of(Fixtures.root()))), ServerConfig.of(Fixtures.root()));

	private JSONObject request(int id, String method, JSONObject params) {
		JSONObject ret = new JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method);
		return params == null ? ret : ret.put("params", params);
	}

	private JSONObject call(int id, String tool, JSONObject arguments) {
		return (JSONObject) server.handleLine(request(id, "tools/call",
				new JSONObject().put("name", tool).put("arguments", arguments)).toString());
	}

	@Test
	public void testInitialize() {
		JSONObject response = (JSONObject) server.handleLine(request(1, "initialize", new JSONObject()
				.put("protocolVersion", "2025-06-18").put("capabilities", new JSONObject())
				.put("clientInfo", new JSONObject().put("name", "test").put("version", "1"))).toString());
		assertEquals(1, response.get("id"));
		JSONObject result = response.getJSONObject("result");
		assertEquals("2025-06-18", result.getString("protocolVersion"));
		assertFalse(result.getJSONObject("capabilities").getJSONObject("tools").getBoolean("listChanged"));
		assertEquals("unbbayes-mcp", result.getJSONObject("serverInfo").getString("name"));
		JSONObject resources = result.getJSONObject("capabilities").getJSONObject("resources");
		assertFalse(resources.getBoolean("subscribe"));
		assertFalse(resources.getBoolean("listChanged"));

		// an older revision is echoed; an unknown one gets ours
		response = (JSONObject) server.handleLine(request(2, "initialize",
				new JSONObject().put("protocolVersion", "2024-11-05")).toString());
		assertEquals("2024-11-05", response.getJSONObject("result").getString("protocolVersion"));
		response = (JSONObject) server.handleLine(request(3, "initialize",
				new JSONObject().put("protocolVersion", "1999-01-01")).toString());
		assertEquals(McpServer.PROTOCOL_VERSION, response.getJSONObject("result").getString("protocolVersion"));
	}

	@Test
	public void testToolsList() {
		JSONArray tools = ((JSONObject) server.handleLine(request(1, "tools/list", null).toString()))
				.getJSONObject("result").getJSONArray("tools");
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			names.add(tool.getString("name"));
			assertEquals("object", tool.getJSONObject("inputSchema").getString("type"));
			assertEquals("object", tool.getJSONObject("outputSchema").getString("type"));
			assertTrue(tool.getJSONObject("annotations").getBoolean("readOnlyHint"));
		}
		assertEquals("[open_network, list_nodes, query, expected_utilities, d_separated, get_cpt]", names.toString());
	}

	@Test
	public void testToolCalls() {
		JSONObject opened = call(1, "open_network", new JSONObject().put("path", "asia.net")).getJSONObject("result");
		assertFalse(opened.getBoolean("isError"));
		JSONObject structured = opened.getJSONObject("structuredContent");
		String id = structured.getString("id");
		assertEquals("Chest-clinic", structured.getJSONObject("untrusted").getString("networkName"));
		// the text content carries the same JSON, for clients without structuredContent
		assertEquals(structured.toString(), new JSONObject(opened.getJSONArray("content").getJSONObject(0).getString("text")).toString());

		JSONObject nodes = call(2, "list_nodes", new JSONObject().put("id", id)).getJSONObject("result");
		assertEquals(8, nodes.getJSONObject("structuredContent").getJSONArray("nodes").length());

		JSONObject query = call(3, "query", new JSONObject().put("id", id)
				.put("evidence", new JSONObject().put("A", "yes").put("S", new JSONObject().put("not", "no"))
						.put("X", new JSONObject().put("likelihood", new JSONArray().put(1).put(1))))
				.put("targets", new JSONArray().put("T"))).getJSONObject("result");
		assertFalse(query.toString(), query.getBoolean("isError"));
		JSONObject result = query.getJSONObject("structuredContent");
		assertEquals(0.05, result.getJSONObject("posteriors").getJSONObject("T").getDouble("yes"), 1e-6);
		assertEquals("yes", result.getJSONObject("evidence").getJSONObject("A").getString("state"));
		assertEquals("no", result.getJSONObject("evidence").getJSONObject("S").getString("not"));
		assertEquals("JunctionTreeAlgorithm", result.getString("algorithm"));
	}

	/** The phase 2 tools through tools/call: structured results, and tool errors with their codes. */
	@Test
	public void testPhase2ToolCalls() {
		String car = call(1, "open_network", new JSONObject().put("path", "car_buyer.net")).getJSONObject("result")
				.getJSONObject("structuredContent").getString("id");
		JSONObject eu = call(2, "expected_utilities", new JSONObject().put("id", car)
				.put("evidence", new JSONObject().put("C7", "peach"))).getJSONObject("result");
		assertFalse(eu.toString(), eu.getBoolean("isError"));
		JSONArray decisions = eu.getJSONObject("structuredContent").getJSONArray("decisions");
		assertEquals(3, decisions.length());
		JSONObject d3 = decisions.getJSONObject(2);
		assertEquals("D3", d3.getString("node"));
		assertEquals(60.0, d3.getJSONObject("expectedUtilities").getDouble("buy"), 1e-4);
		assertEquals("buy", d3.getString("best"));
		assertEquals("peach", eu.getJSONObject("structuredContent").getJSONObject("evidence").getJSONObject("C7").getString("state"));

		String asia = call(3, "open_network", new JSONObject().put("path", "asia.net")).getJSONObject("result")
				.getJSONObject("structuredContent").getString("id");
		assertEquals(ToolException.NOT_AN_INFLUENCE_DIAGRAM,
				errorCode(call(4, "expected_utilities", new JSONObject().put("id", asia))));

		// a single name or an array, for x, y and z
		JSONObject sep = call(5, "d_separated", new JSONObject().put("id", asia).put("x", "A").put("y", new JSONArray().put("S"))
				.put("z", new JSONArray())).getJSONObject("result");
		assertFalse(sep.toString(), sep.getBoolean("isError"));
		assertTrue(sep.getJSONObject("structuredContent").getBoolean("dSeparated"));
		// in the order of the file (the README quotes this result)
		assertEquals("[\"B\",\"S\",\"L\"]", sep.getJSONObject("structuredContent").getJSONArray("dSeparatedFromX").toString());
		JSONObject onlySet = call(6, "d_separated", new JSONObject().put("id", asia).put("x", "A")).getJSONObject("result");
		assertFalse(onlySet.getJSONObject("structuredContent").has("dSeparated"));
		assertEquals(ToolException.INVALID_ARGUMENTS, errorCode(call(7, "d_separated",
				new JSONObject().put("id", asia).put("x", "A").put("y", "S").put("z", "A"))));
		assertEquals(ToolException.UNKNOWN_NODE, errorCode(call(8, "d_separated",
				new JSONObject().put("id", asia).put("x", "Nope").put("y", "S"))));
		assertEquals(ToolException.INVALID_ARGUMENTS, errorCode(call(9, "d_separated",
				new JSONObject().put("id", asia).put("x", 3))));
		assertEquals(ToolException.INVALID_ARGUMENTS, errorCode(call(10, "d_separated", new JSONObject().put("id", asia))));

		JSONObject cpt = call(11, "get_cpt", new JSONObject().put("id", asia).put("node", "T")).getJSONObject("result");
		assertFalse(cpt.toString(), cpt.getBoolean("isError"));
		JSONObject table = cpt.getJSONObject("structuredContent");
		assertEquals("[\"A\"]", table.getJSONArray("parents").toString());
		assertEquals(0.05, table.getJSONArray("rows").getJSONObject(0).getJSONArray("values").getDouble(0), 0);
		assertEquals("yes", table.getJSONArray("rows").getJSONObject(0).getJSONObject("parents").getString("A"));
		assertEquals(ToolException.UNKNOWN_NODE, errorCode(call(12, "get_cpt", new JSONObject().put("id", asia).put("node", "Nope"))));
		assertEquals(ToolException.UNSUPPORTED_NODE, errorCode(call(13, "get_cpt", new JSONObject().put("id", car).put("node", "D1"))));
	}

	private static String errorCode(JSONObject response) {
		JSONObject result = response.getJSONObject("result");
		assertTrue(result.toString(), result.getBoolean("isError"));
		return new JSONObject(result.getJSONArray("content").getJSONObject(0).getString("text")).getJSONObject("error")
				.getString("code");
	}

	/** resources/list, resources/templates/list and resources/read (MCP 2025-06-18). */
	@Test
	public void testNetworkResource() {
		JSONObject templates = ((JSONObject) server.handleLine(request(1, "resources/templates/list", null).toString()))
				.getJSONObject("result");
		JSONObject template = templates.getJSONArray("resourceTemplates").getJSONObject(0);
		assertEquals("network://{id}", template.getString("uriTemplate"));
		assertEquals("application/json", template.getString("mimeType"));

		JSONArray none = ((JSONObject) server.handleLine(request(2, "resources/list", null).toString()))
				.getJSONObject("result").getJSONArray("resources");
		assertEquals(0, none.length());

		String id = call(3, "open_network", new JSONObject().put("path", "asia.net")).getJSONObject("result")
				.getJSONObject("structuredContent").getString("id");
		JSONArray listed = ((JSONObject) server.handleLine(request(4, "resources/list", new JSONObject()).toString()))
				.getJSONObject("result").getJSONArray("resources");
		assertEquals(1, listed.length());
		JSONObject resource = listed.getJSONObject(0);
		assertEquals("network://" + id, resource.getString("uri"));
		assertEquals(id, resource.getString("name"));
		assertEquals("asia.net", resource.getString("title"));
		assertEquals("application/json", resource.getString("mimeType"));

		JSONObject read = ((JSONObject) server.handleLine(request(5, "resources/read",
				new JSONObject().put("uri", "network://" + id)).toString())).getJSONObject("result");
		JSONObject content = read.getJSONArray("contents").getJSONObject(0);
		assertEquals("network://" + id, content.getString("uri"));
		assertEquals("application/json", content.getString("mimeType"));
		JSONObject summary = new JSONObject(content.getString("text"));
		assertEquals(id, summary.getString("id"));
		assertEquals("net", summary.getString("format"));
		assertEquals(8, summary.getInt("nodeCount"));
		assertEquals(64, summary.getString("sha256").length());
		assertEquals(8, summary.getJSONArray("nodes").length());
		assertEquals("Chest-clinic", summary.getJSONObject("untrusted").getString("networkName"));
		assertTrue(summary.has("dataNotice"));
		assertFalse(summary.has("alreadyOpen"));
		// the same nodes as list_nodes
		assertEquals(call(6, "list_nodes", new JSONObject().put("id", id)).getJSONObject("result")
				.getJSONObject("structuredContent").getJSONArray("nodes").toString(), summary.getJSONArray("nodes").toString());

		JSONObject missing = (JSONObject) server.handleLine(request(7, "resources/read",
				new JSONObject().put("uri", "network://net-999")).toString());
		assertEquals(McpServer.RESOURCE_NOT_FOUND, missing.getJSONObject("error").getInt("code"));
		assertEquals("network://net-999", missing.getJSONObject("error").getJSONObject("data").getString("uri"));
		JSONObject otherScheme = (JSONObject) server.handleLine(request(8, "resources/read",
				new JSONObject().put("uri", "file:///etc/passwd")).toString());
		assertEquals(McpServer.RESOURCE_NOT_FOUND, otherScheme.getJSONObject("error").getInt("code"));
		JSONObject noUri = (JSONObject) server.handleLine(request(9, "resources/read", new JSONObject()).toString());
		assertEquals(McpServer.INVALID_PARAMS, noUri.getJSONObject("error").getInt("code"));
	}

	/** Failures of a tool are tool results with isError and a code, not protocol errors. */
	@Test
	public void testToolErrors() {
		JSONObject refused = call(1, "open_network", new JSONObject().put("path", "/etc/passwd")).getJSONObject("result");
		assertTrue(refused.getBoolean("isError"));
		JSONObject error = new JSONObject(refused.getJSONArray("content").getJSONObject(0).getString("text")).getJSONObject("error");
		assertEquals(ToolException.PATH_NOT_ALLOWED, error.getString("code"));
		assertFalse(refused.has("structuredContent"));

		JSONObject missing = call(2, "query", new JSONObject()).getJSONObject("result");
		assertTrue(missing.getBoolean("isError"));

		JSONObject badEvidence = call(3, "query", new JSONObject().put("id", "net-1")
				.put("evidence", new JSONObject().put("A", 3))).getJSONObject("result");
		assertTrue(badEvidence.getBoolean("isError"));
	}

	@Test
	public void testProtocolErrors() {
		assertEquals(McpServer.PARSE_ERROR, ((JSONObject) server.handleLine("{not json")).getJSONObject("error").getInt("code"));
		assertEquals(McpServer.METHOD_NOT_FOUND, ((JSONObject) server.handleLine(request(1, "prompts/list", null).toString()))
				.getJSONObject("error").getInt("code"));
		assertEquals(McpServer.INVALID_PARAMS, call(2, "no_such_tool", new JSONObject()).getJSONObject("error").getInt("code"));
		assertEquals(McpServer.INVALID_REQUEST, ((JSONObject) server.handleLine("{\"id\":4,\"method\":\"ping\"}"))
				.getJSONObject("error").getInt("code"));
		// a string id is echoed as a string
		assertEquals("a", ((JSONObject) server.handleLine("{\"jsonrpc\":\"2.0\",\"id\":\"a\",\"method\":\"ping\"}")).get("id"));
	}

	@Test
	public void testNotificationsAndResponsesGetNoAnswer() {
		assertNull(server.handleLine("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"));
		assertNull(server.handleLine("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/cancelled\",\"params\":{\"requestId\":1}}"));
		assertNull(server.handleLine("{\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{}}"));
	}

	@Test
	public void testBatch() {
		JSONArray responses = (JSONArray) server.handleLine("[{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"},"
				+ "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}]");
		assertEquals(1, responses.length());
	}

	/** serve(): one JSON-RPC message per output line, blank lines and notifications ignored, CRLF accepted. */
	@Test
	public void testServeWritesOneMessagePerLine() throws Exception {
		String input = request(1, "initialize", new JSONObject().put("protocolVersion", "2025-06-18")) + "\r\n"
				+ "\n"
				+ "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n"
				+ request(2, "tools/list", null) + "\n"
				+ call(0, "list_nodes", new JSONObject()).toString().length() // not a message: a number is invalid
				+ "\n"
				+ request(3, "tools/call", new JSONObject().put("name", "open_network")
						.put("arguments", new JSONObject().put("path", "asia.net")));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		server.serve(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), out);
		String[] lines = new String(out.toByteArray(), StandardCharsets.UTF_8).split("\n", -1);
		assertEquals("", lines[lines.length - 1]);
		assertEquals(5, lines.length);
		for (int i = 0; i < lines.length - 1; i++) {
			assertEquals("2.0", new JSONObject(lines[i]).getString("jsonrpc"));
		}
		assertEquals(McpServer.INVALID_REQUEST, new JSONObject(lines[2]).getJSONObject("error").getInt("code"));
	}
}
