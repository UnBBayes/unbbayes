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
		assertEquals("[open_network, list_nodes, query]", names.toString());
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
		assertEquals(McpServer.METHOD_NOT_FOUND, ((JSONObject) server.handleLine(request(1, "resources/list", null).toString()))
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
