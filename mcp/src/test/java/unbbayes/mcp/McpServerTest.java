package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;

/** The JSON-RPC 2.0 / MCP message handling, in process. */
public class McpServerTest {

	private final McpServer server = new McpServer(Fixtures.tools(ServerConfig.of(Fixtures.root())),
			ServerConfig.of(Fixtures.root()));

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

	/** Every action of the action layer is a tool, with a network argument where it applies. */
	@Test
	public void testToolsList() {
		JSONArray tools = ((JSONObject) server.handleLine(request(1, "tools/list", null).toString()))
				.getJSONObject("result").getJSONArray("tools");
		ActionRegistry registry = McpTools.standardRegistry();
		List<String> names = new ArrayList<String>();
		List<String> readOnlyNames = new ArrayList<String>();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			String name = tool.getString("name");
			names.add(name);
			JSONObject schema = tool.getJSONObject("inputSchema");
			assertEquals("object", schema.getString("type"));
			boolean starter = name.equals("new_network") || name.equals("create_network") || name.equals("open_network") || name.equals("bayes_update");
			assertEquals(name, !starter, schema.getJSONObject("properties").has("network"));
			// the hint comes from the action's own flag, not a hard-coded list that every new
			// read-only action would break (#1017)
			Action action = registry.get(name);
			assertNotNull(name, action);
			assertEquals(name, action.isReadOnly(), tool.getJSONObject("annotations").getBoolean("readOnlyHint"));
			if (action.isReadOnly()) {
				readOnlyNames.add(name);
			}
		}
		// guard against the derivation passing vacuously: some tools read, the editing ones do not
		assertTrue(readOnlyNames.toString(), readOnlyNames.containsAll(java.util.Arrays.asList("query", "get_cpt",
				"describe_network", "expected_utilities")));
		assertFalse(readOnlyNames.toString(), readOnlyNames.contains("set_cpt") || readOnlyNames.contains("add_node")
				|| readOnlyNames.contains("save_network"));
		assertTrue(names.toString(), names.containsAll(java.util.Arrays.asList("open_network", "query", "get_cpt",
				"expected_utilities", "d_separated", "new_network", "add_node", "add_edge", "set_cpt", "save_network",
				"batch", "create_network", "check_network", "set_cpt_from_counts")));
		// set_cpt takes provenance (#735)
		for (int i = 0; i < tools.length(); i++) {
			if (tools.getJSONObject(i).getString("name").equals("set_cpt")) {
				JSONObject source = tools.getJSONObject(i).getJSONObject("inputSchema").getJSONObject("properties")
						.getJSONObject("source");
				assertEquals("[\"data\",\"literature\",\"llm\",\"user\"]", source.getJSONArray("enum").toString());
			}
		}
	}

	/** --read-only offers no tool that edits a network or writes a file. */
	@Test
	public void testReadOnlyToolsList() {
		McpServer readOnly = new McpServer(Fixtures.tools(ServerConfig.of(Fixtures.root()).withReadOnly(true)),
				ServerConfig.of(Fixtures.root()));
		JSONArray tools = ((JSONObject) readOnly.handleLine(request(1, "tools/list", null).toString()))
				.getJSONObject("result").getJSONArray("tools");
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < tools.length(); i++) {
			names.add(tools.getJSONObject(i).getString("name"));
		}
		assertTrue(names.toString(), names.contains("open_network") && names.contains("query"));
		for (String edit : new String[] { "new_network", "create_network", "add_node", "set_cpt", "save_network", "batch",
				"undo" }) {
			assertFalse(edit, names.contains(edit));
		}
		JSONObject refused = (JSONObject) readOnly.handleLine(request(2, "tools/call",
				new JSONObject().put("name", "save_network").put("arguments", new JSONObject())).toString());
		assertEquals(McpServer.INVALID_PARAMS, refused.getJSONObject("error").getInt("code"));
	}

	@Test
	public void testToolCalls() {
		JSONObject opened = call(1, "open_network", new JSONObject().put("path", "asia.net")).getJSONObject("result");
		assertFalse(opened.toString(), opened.getBoolean("isError"));
		JSONObject structured = opened.getJSONObject("structuredContent");
		String id = structured.getString("network");
		assertEquals("n1", id);
		assertEquals(8, structured.getJSONObject("data").getJSONArray("nodes").length());
		// the text content carries the same JSON, for clients without structuredContent
		assertEquals(structured.toString(), new JSONObject(opened.getJSONArray("content").getJSONObject(0).getString("text")).toString());

		JSONObject query = call(3, "query", new JSONObject().put("network", id)
				.put("evidence", new JSONObject().put("A", "yes").put("S", new JSONObject().put("not", "no"))
						.put("X", new JSONObject().put("likelihood", new JSONArray().put(1).put(1))))
				.put("targets", new JSONArray().put("T"))).getJSONObject("result");
		assertFalse(query.toString(), query.getBoolean("isError"));
		JSONObject result = query.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(0.05, result.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals("yes", result.getJSONObject("evidence").getString("A"));
		assertEquals("no", result.getJSONObject("evidence").getJSONObject("S").getString("not"));
		assertEquals("junction tree", result.getString("algorithm"));
		// without "network", the network used last
		assertFalse(call(4, "describe_network", new JSONObject()).getJSONObject("result").getBoolean("isError"));
	}

	/** An LLM client builds the disease-test network, queries it, saves it and opens it again. */
	@Test
	public void testBuildQuerySave() throws Exception {
		String id = call(1, "new_network", new JSONObject().put("name", "DiseaseTest")).getJSONObject("result")
				.getJSONObject("structuredContent").getString("network");
		JSONObject batch = call(2, "batch", new JSONObject().put("network", id).put("actions", new JSONArray(
				"[{\"action\":\"add_node\",\"args\":{\"name\":\"Disease\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Test\",\"states\":[\"positive\",\"negative\"]}},"
				+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"Disease\",\"to\":\"Test\"}},"
				+ "{\"action\":\"set_cpt\",\"args\":{\"node\":\"Disease\",\"probabilities\":[0.01,0.99]}},"
				+ "{\"action\":\"set_cpt\",\"args\":{\"node\":\"Test\",\"probabilities\":[[0.9,0.1],[0.05,0.95]]}}]")))
				.getJSONObject("result");
		assertFalse(batch.toString(), batch.getBoolean("isError"));
		JSONObject query = call(3, "query", new JSONObject().put("targets", "Disease")
				.put("evidence", new JSONObject().put("Test", "positive"))).getJSONObject("result")
				.getJSONObject("structuredContent");
		assertEquals(0.009 / 0.0585, query.getJSONObject("data").getJSONArray("posteriors").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 1e-5);
		assertTrue(query.getString("summary").startsWith("P(Disease | Test = positive) = yes 0.1538"));
		java.io.File saved = new java.io.File(Fixtures.root().toFile(), "mcp-test-disease.net");
		try {
			JSONObject save = call(4, "save_network", new JSONObject().put("path", saved.getName())).getJSONObject("result");
			assertFalse(save.toString(), save.getBoolean("isError"));
			assertTrue(saved.isFile());
			String reopened = call(5, "open_network", new JSONObject().put("path", saved.getName()))
					.getJSONObject("result").getJSONObject("structuredContent").getString("network");
			assertEquals("n2", reopened);
			// the first network is still open by its id
			assertFalse(call(6, "describe_network", new JSONObject().put("network", id)).getJSONObject("result")
					.getBoolean("isError"));
		} finally {
			saved.delete();
		}
		assertEquals(McpTools.UNKNOWN_NETWORK, errorCode(call(7, "query", new JSONObject().put("network", "n99"))));
	}

	/**
	 * Provenance through tools/call (#735): set_cpt with a source, set_cpt_from_counts, get_cpt
	 * and describe_network report it, and save_network and open_network keep it.
	 */
	@Test
	public void testProvenanceAndCounts() throws Exception {
		String id = call(1, "new_network", new JSONObject().put("name", "Ads")).getJSONObject("result")
				.getJSONObject("structuredContent").getString("network");
		JSONObject batch = call(2, "batch", new JSONObject().put("network", id).put("actions", new JSONArray(
				"[{\"action\":\"add_node\",\"args\":{\"name\":\"Mobile\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Click\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"Mobile\",\"to\":\"Click\"}},"
				+ "{\"action\":\"set_cpt\",\"args\":{\"node\":\"Mobile\",\"probabilities\":[0.6,0.4],"
				+ "\"source\":\"literature\",\"reference\":\"https://example.org/report\",\"range\":[0.55,0.65]}}]")))
				.getJSONObject("result");
		assertFalse(batch.toString(), batch.getBoolean("isError"));
		JSONObject counts = call(3, "set_cpt_from_counts", new JSONObject().put("node", "Click")
				.put("reference", "SELECT mobile, click, COUNT(*) FROM visits GROUP BY 1, 2")
				.put("counts", new JSONArray("[{\"given\":{\"Mobile\":\"yes\"},\"state\":\"yes\",\"count\":30},"
						+ "{\"given\":{\"Mobile\":\"yes\"},\"state\":\"no\",\"count\":970}]")))
				.getJSONObject("result");
		assertFalse(counts.toString(), counts.getBoolean("isError"));
		JSONObject data = counts.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(0.03, data.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals(1, data.getJSONArray("rowsWithoutCounts").length());

		JSONObject described = call(4, "describe_network", new JSONObject()).getJSONObject("result")
				.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(1, described.getJSONArray("nodes").getJSONObject(0).getJSONObject("provenance").getInt("literature"));
		JSONObject checked = call(10, "check_network", new JSONObject()).getJSONObject("result")
				.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(1, checked.getJSONObject("provenance").getJSONObject("Click").getInt("data"));

		java.io.File saved = new java.io.File(Fixtures.root().toFile(), "mcp-test-provenance.net");
		java.io.File side = new java.io.File(saved.getPath() + ".provenance.json");
		try {
			JSONObject save = call(5, "save_network", new JSONObject().put("path", saved.getName())).getJSONObject("result");
			assertFalse(save.toString(), save.getBoolean("isError"));
			assertTrue(side.isFile());
			call(6, "open_network", new JSONObject().put("path", saved.getName()));
			JSONObject table = call(7, "get_cpt", new JSONObject().put("node", "Click")).getJSONObject("result")
					.getJSONObject("structuredContent").getJSONObject("data");
			assertEquals("data", table.getJSONObject("provenance").getString("source"));
			JSONObject first = table.getJSONArray("rows").getJSONObject(0).getJSONObject("provenance");
			assertEquals(1000, first.getDouble("total"), 0);
			assertTrue(table.getJSONArray("rows").getJSONObject(1).isNull("provenance"));
			JSONObject mobile = call(8, "get_cpt", new JSONObject().put("node", "Mobile")).getJSONObject("result")
					.getJSONObject("structuredContent").getJSONObject("data");
			assertEquals("https://example.org/report", mobile.getJSONObject("provenance").getString("reference"));
		} finally {
			saved.delete();
			side.delete();
		}
		assertEquals("invalid_arguments", errorCode(call(9, "set_cpt", new JSONObject().put("node", "Mobile")
				.put("probabilities", new JSONArray().put(0.5).put(0.5)).put("source", "guess"))));
	}

	/**
	 * create_network (#734) starts a network like new_network: a new id, then check_network and a
	 * query on it. A spec with an error opens no network.
	 */
	@Test
	public void testCreateAndCheckNetwork() {
		call(1, "open_network", new JSONObject().put("path", "asia.net"));
		JSONObject spec = new JSONObject("{\"name\":\"DiseaseTest\",\"nodes\":["
				+ "{\"name\":\"Disease\",\"states\":[\"yes\",\"no\"],\"cpt\":[{\"probabilities\":[0.01,0.99]}]},"
				+ "{\"name\":\"Test\",\"states\":[\"positive\",\"negative\"],\"parents\":[\"Disease\"],\"cpt\":["
				+ "{\"given\":{\"Disease\":\"yes\"},\"probabilities\":[0.9,0.1]},"
				+ "{\"given\":{\"Disease\":\"no\"},\"probabilities\":[0.05,0.95]}]}]}");
		JSONObject created = call(2, "create_network", spec).getJSONObject("result");
		assertFalse(created.toString(), created.getBoolean("isError"));
		JSONObject structured = created.getJSONObject("structuredContent");
		assertEquals("n2", structured.getString("network"));
		assertTrue(structured.getBoolean("undoable"));
		assertEquals(0, structured.getJSONObject("data").getJSONObject("check").getInt("count"));

		JSONObject check = call(3, "check_network", new JSONObject().put("network", "n2")).getJSONObject("result");
		assertFalse(check.toString(), check.getBoolean("isError"));
		assertEquals("No problems found.", check.getJSONObject("structuredContent").getString("summary"));
		JSONObject query = call(4, "query", new JSONObject().put("targets", "Disease")
				.put("evidence", new JSONObject().put("Test", "positive"))).getJSONObject("result")
				.getJSONObject("structuredContent");
		assertEquals("n2", query.getString("network"));
		assertEquals(0.009 / 0.0585, query.getJSONObject("data").getJSONArray("posteriors").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 1e-5);
		// the first network is still open
		assertFalse(call(5, "describe_network", new JSONObject().put("network", "n1")).getJSONObject("result")
				.getBoolean("isError"));

		// an error opens nothing: the next network is still n3
		spec.getJSONArray("nodes").getJSONObject(1).put("parents", new JSONArray().put("Nope"));
		assertEquals("unknown_node", errorCode(call(6, "create_network", spec)));
		JSONObject again = call(7, "create_network", new JSONObject().put("name", "One").put("nodes",
				new JSONArray().put(new JSONObject().put("name", "A").put("states", new JSONArray().put("y").put("n")))))
				.getJSONObject("result");
		assertEquals("n3", again.getJSONObject("structuredContent").getString("network"));
		assertEquals("A", again.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("defaultTables")
				.getJSONObject(0).getString("node"));
	}

	/** The analyses through tools/call. */
	@Test
	public void testAnalysisToolCalls() {
		call(1, "open_network", new JSONObject().put("path", "car_buyer.net"));
		JSONObject eu = call(2, "expected_utilities", new JSONObject()
				.put("evidence", new JSONObject().put("C7", "peach"))).getJSONObject("result");
		assertFalse(eu.toString(), eu.getBoolean("isError"));
		JSONArray decisions = eu.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("decisions");
		assertEquals(3, decisions.length());
		JSONObject d3 = decisions.getJSONObject(2);
		assertEquals("D3", d3.getString("node"));
		int buy = -1;
		for (int i = 0; i < d3.getJSONArray("options").length(); i++) {
			buy = d3.getJSONArray("options").getString(i).equals("buy") ? i : buy;
		}
		assertEquals(60.0, d3.getJSONArray("expectedUtilities").getDouble(buy), 1e-4);
		assertEquals("buy", d3.getString("best"));

		call(3, "open_network", new JSONObject().put("path", "asia.net"));
		assertEquals("unsupported_node", errorCode(call(4, "expected_utilities", new JSONObject())));
		JSONObject sep = call(5, "d_separated", new JSONObject().put("x", "A").put("y", new JSONArray().put("S")))
				.getJSONObject("result");
		assertFalse(sep.toString(), sep.getBoolean("isError"));
		JSONObject data = sep.getJSONObject("structuredContent").getJSONObject("data");
		assertTrue(data.getBoolean("dSeparated"));
		assertEquals("[\"B\",\"S\",\"L\"]", data.getJSONArray("dSeparatedFromX").toString());
		assertEquals("invalid_arguments", errorCode(call(6, "d_separated", new JSONObject().put("x", 3))));

		JSONObject cpt = call(7, "get_cpt", new JSONObject().put("node", "T")).getJSONObject("result");
		JSONObject table = cpt.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals("[\"A\"]", table.getJSONArray("parents").toString());
		assertEquals(0.05, table.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 0);
		assertEquals("yes", table.getJSONArray("rows").getJSONObject(0).getJSONObject("given").getString("A"));
		assertEquals("unknown_node", errorCode(call(8, "get_cpt", new JSONObject().put("node", "Nope"))));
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
				.getJSONObject("structuredContent").getString("network");
		JSONArray listed = ((JSONObject) server.handleLine(request(4, "resources/list", new JSONObject()).toString()))
				.getJSONObject("result").getJSONArray("resources");
		assertEquals(1, listed.length());
		JSONObject resource = listed.getJSONObject(0);
		assertEquals("network://" + id, resource.getString("uri"));
		assertEquals(id, resource.getString("name"));
		assertEquals("application/json", resource.getString("mimeType"));

		JSONObject read = ((JSONObject) server.handleLine(request(5, "resources/read",
				new JSONObject().put("uri", "network://" + id)).toString())).getJSONObject("result");
		JSONObject content = read.getJSONArray("contents").getJSONObject(0);
		assertEquals("network://" + id, content.getString("uri"));
		JSONObject summary = new JSONObject(content.getString("text"));
		assertEquals(id, summary.getString("network"));
		assertEquals(8, summary.getJSONArray("nodes").length());
		assertTrue(summary.has("dataNotice"));

		JSONObject missing = (JSONObject) server.handleLine(request(7, "resources/read",
				new JSONObject().put("uri", "network://n999")).toString());
		assertEquals(McpServer.RESOURCE_NOT_FOUND, missing.getJSONObject("error").getInt("code"));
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
		assertEquals("path_not_allowed", error.getString("code"));

		JSONObject missing = call(2, "query", new JSONObject()).getJSONObject("result");
		assertTrue(missing.getBoolean("isError"));

		JSONObject badEvidence = call(3, "query", new JSONObject().put("network", "n1")
				.put("evidence", new JSONObject().put("A", 3))).getJSONObject("result");
		assertTrue(badEvidence.getBoolean("isError"));
	}

	@Test
	public void testProtocolErrors() {
		assertEquals(McpServer.PARSE_ERROR, ((JSONObject) server.handleLine("{not json")).getJSONObject("error").getInt("code"));
		assertEquals(McpServer.METHOD_NOT_FOUND, ((JSONObject) server.handleLine(request(1, "completion/complete", null).toString()))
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
				+ "42" // not a message: a number is invalid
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
