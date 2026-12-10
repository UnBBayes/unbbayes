package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

/**
 * Revision 2026-07-28 (#726), the stateless one: {@code server/discover} instead of
 * {@code initialize}, {@code resultType} on every result, cache hints on the list results, no
 * {@code ping}, and over HTTP the {@code Mcp-Method}/{@code Mcp-Name} headers checked against the
 * body. Older clients must see exactly what they saw before. The in-process tests drive
 * {@link McpServer#handleLine(String)} (the stdio path); the HTTP tests drive a real
 * {@link HttpTransport} on a free port.
 */
public class StatelessProtocolTest {

	private static final String META = McpServer.META_PROTOCOL_VERSION;
	private static final String VERSION = McpServer.STATELESS_VERSION;

	private final McpServer server = new McpServer(Fixtures.tools(ServerConfig.of(Fixtures.root())),
			ServerConfig.of(Fixtures.root()));
	private HttpTransport transport;
	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private int nextId = 1;

	@After
	public void stop() {
		if (transport != null) {
			transport.stop();
		}
	}

	/** params with the {@code _meta} a 2026-07-28 client sends on every request. */
	private static JSONObject stateless(JSONObject params) {
		JSONObject ret = params == null ? new JSONObject() : params;
		return ret.put("_meta", new JSONObject().put(META, VERSION)
				.put("io.modelcontextprotocol/clientCapabilities", new JSONObject())
				.put("io.modelcontextprotocol/clientInfo", new JSONObject().put("name", "test").put("version", "1")));
	}

	private String message(String method, JSONObject params) {
		JSONObject message = new JSONObject().put("jsonrpc", "2.0").put("id", nextId++).put("method", method);
		return (params == null ? message : message.put("params", params)).toString();
	}

	private JSONObject handle(String method, JSONObject params) {
		return (JSONObject) server.handleLine(message(method, params));
	}

	/** server/discover answers with the versions, capabilities and the required result fields. */
	@Test
	public void testDiscover() {
		JSONObject response = handle("server/discover", stateless(null));
		JSONObject result = response.getJSONObject("result");
		assertEquals("complete", result.getString("resultType"));
		assertEquals(new JSONArray(Collections.singletonList(VERSION)).toString(), result.getJSONArray("supportedVersions").toString());
		assertTrue(result.getJSONObject("capabilities").has("tools"));
		assertTrue(result.getLong("ttlMs") > 0);
		assertEquals("public", result.getString("cacheScope"));
		assertTrue(result.getString("instructions").contains("UnBBayes"));
		assertEquals("unbbayes-mcp", result.getJSONObject("_meta").getJSONObject(McpServer.META_SERVER_INFO).getString("name"));
	}

	/** Every result of a stateless request has resultType; the lists and reads carry the cache hints. */
	@Test
	public void testResultsAreComplete() {
		JSONObject tools = handle("tools/list", stateless(null)).getJSONObject("result");
		assertEquals("complete", tools.getString("resultType"));
		assertTrue(tools.getJSONArray("tools").length() > 0);
		assertEquals("public", tools.getString("cacheScope"));
		assertTrue(tools.has("ttlMs"));

		JSONObject call = handle("tools/call", stateless(new JSONObject().put("name", "open_network")
				.put("arguments", new JSONObject().put("path", Fixtures.path("asia.net"))))).getJSONObject("result");
		assertEquals("complete", call.getString("resultType"));
		assertFalse(call.getBoolean("isError"));
		assertFalse("a tool result is not cacheable", call.has("ttlMs"));

		JSONObject resources = handle("resources/list", stateless(null)).getJSONObject("result");
		assertEquals("complete", resources.getString("resultType"));
		assertEquals("open networks change: stale at once", 0, resources.getLong("ttlMs"));
		assertEquals("private", resources.getString("cacheScope"));
		String uri = resources.getJSONArray("resources").getJSONObject(0).getString("uri");

		JSONObject read = handle("resources/read", stateless(new JSONObject().put("uri", uri))).getJSONObject("result");
		assertEquals("complete", read.getString("resultType"));
		assertTrue(read.has("ttlMs"));

		JSONObject templates = handle("resources/templates/list", stateless(null)).getJSONObject("result");
		assertEquals("complete", templates.getString("resultType"));
		assertTrue(templates.has("ttlMs"));
	}

	/** A failing tool is still a complete result (isError), as the spec treats it. */
	@Test
	public void testToolErrorIsAComplete() {
		JSONObject call = handle("tools/call", stateless(new JSONObject().put("name", "query")
				.put("arguments", new JSONObject()))).getJSONObject("result");
		assertEquals("complete", call.getString("resultType"));
	}

	/** ping is gone in 2026-07-28; an unsupported revision gets -32022 with what is supported. */
	@Test
	public void testPingAndUnsupportedVersion() {
		JSONObject ping = handle("ping", stateless(null));
		assertEquals(McpServer.METHOD_NOT_FOUND, ping.getJSONObject("error").getInt("code"));

		JSONObject future = new JSONObject().put("_meta", new JSONObject().put(META, "2099-01-01"));
		JSONObject response = handle("tools/list", future);
		JSONObject error = response.getJSONObject("error");
		assertEquals(McpServer.UNSUPPORTED_PROTOCOL_VERSION, error.getInt("code"));
		assertEquals("2099-01-01", error.getJSONObject("data").getString("requested"));
		assertTrue(error.getJSONObject("data").getJSONArray("supported").toString().contains(VERSION));
	}

	/** A stateless request without clientCapabilities in _meta is malformed: -32602 (stdio too). */
	@Test
	public void testMissingClientCapabilities() {
		JSONObject params = new JSONObject().put("_meta", new JSONObject().put(META, VERSION));
		JSONObject response = handle("tools/list", params);
		assertEquals(McpServer.INVALID_PARAMS, response.getJSONObject("error").getInt("code"));
	}

	/** server/discover without the stateless marker is a legacy request: method not found. */
	@Test
	public void testDiscoverNeedsTheMarker() {
		assertEquals(McpServer.METHOD_NOT_FOUND, handle("server/discover", null).getJSONObject("error").getInt("code"));
	}

	/** Legacy clients see what they saw before: no resultType, no cache hints, ping answers. */
	@Test
	public void testLegacyUnchanged() {
		JSONObject tools = handle("tools/list", null).getJSONObject("result");
		assertFalse(tools.has("resultType"));
		assertFalse(tools.has("ttlMs"));
		assertFalse(tools.has("_meta"));
		assertTrue(handle("ping", null).getJSONObject("result").isEmpty());
		JSONObject init = handle("initialize", new JSONObject().put("protocolVersion", "2025-11-25")).getJSONObject("result");
		assertEquals("2025-11-25", init.getString("protocolVersion"));
		assertFalse(init.has("resultType"));
		// a legacy initialize never answers with the stateless revision, even if asked for it
		JSONObject asked = handle("initialize", new JSONObject().put("protocolVersion", VERSION)).getJSONObject("result");
		assertEquals(McpServer.PROTOCOL_VERSION, asked.getString("protocolVersion"));
	}

	// ---- HTTP

	private void startHttp() throws Exception {
		ServerConfig config = ServerConfig.parse(new String[] { "--root", Fixtures.root().toString(), "--http", "0",
				"--no-auth" }, Collections.<String, String>emptyMap());
		transport = new HttpTransport(new McpServer(Fixtures.tools(config), config), config);
		transport.start();
	}

	/** A POST with the 2026-07-28 headers; pass null to leave a header out. */
	private HttpResponse<String> post(String body, String versionHeader, String methodHeader, String nameHeader)
			throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(transport.endpoint().toString()))
				.timeout(Duration.ofSeconds(60)).header("Content-Type", "application/json")
				.header("Accept", "application/json, text/event-stream")
				.POST(HttpRequest.BodyPublishers.ofString(body));
		if (versionHeader != null) {
			request.header(HttpTransport.PROTOCOL_HEADER, versionHeader);
		}
		if (methodHeader != null) {
			request.header(HttpTransport.METHOD_HEADER, methodHeader);
		}
		if (nameHeader != null) {
			request.header(HttpTransport.NAME_HEADER, nameHeader);
		}
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static int errorCode(HttpResponse<String> response) {
		return new JSONObject(response.body()).getJSONObject("error").getInt("code");
	}

	/** discover, tools/list and a tools/call over HTTP with correct headers, and no session header back. */
	@Test
	public void testHttpStatelessConversation() throws Exception {
		startHttp();
		HttpResponse<String> discover = post(message("server/discover", stateless(null)), VERSION, "server/discover", null);
		assertEquals(discover.body(), 200, discover.statusCode());
		assertEquals("complete", new JSONObject(discover.body()).getJSONObject("result").getString("resultType"));
		assertTrue("no session is ever issued", discover.headers().firstValue("Mcp-Session-Id").isEmpty());

		HttpResponse<String> list = post(message("tools/list", stateless(null)), VERSION, "tools/list", null);
		assertEquals(200, list.statusCode());

		String call = message("tools/call", stateless(new JSONObject().put("name", "open_network")
				.put("arguments", new JSONObject().put("path", Fixtures.path("asia.net")))));
		HttpResponse<String> opened = post(call, VERSION, "tools/call", "open_network");
		assertEquals(opened.body(), 200, opened.statusCode());
		assertFalse(new JSONObject(opened.body()).getJSONObject("result").getBoolean("isError"));

		// an incoming session header is ignored
		HttpRequest ignored = HttpRequest.newBuilder(transport.endpoint()).header("Content-Type", "application/json")
				.header(HttpTransport.PROTOCOL_HEADER, VERSION).header(HttpTransport.METHOD_HEADER, "tools/list")
				.header("Mcp-Session-Id", "stale").POST(HttpRequest.BodyPublishers.ofString(message("tools/list", stateless(null))))
				.build();
		assertEquals(200, client.send(ignored, HttpResponse.BodyHandlers.ofString()).statusCode());
	}

	/** Missing or wrong Mcp-Method / Mcp-Name, or a header that disagrees with _meta: 400 and -32020. */
	@Test
	public void testHttpHeaderMismatch() throws Exception {
		startHttp();
		String list = message("tools/list", stateless(null));
		HttpResponse<String> noMethod = post(list, VERSION, null, null);
		assertEquals(400, noMethod.statusCode());
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(noMethod));
		HttpResponse<String> wrongMethod = post(list, VERSION, "tools/call", null);
		assertEquals(400, wrongMethod.statusCode());
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(wrongMethod));

		String call = message("tools/call", stateless(new JSONObject().put("name", "query").put("arguments", new JSONObject())));
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(post(call, VERSION, "tools/call", null)));
		HttpResponse<String> wrongName = post(call, VERSION, "tools/call", "describe_network");
		assertEquals(400, wrongName.statusCode());
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(wrongName));

		String read = message("resources/read", stateless(new JSONObject().put("uri", "network://x")));
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(post(read, VERSION, "resources/read", "network://y")));

		// _meta says one revision, the header another (both known to the server)
		JSONObject meta = stateless(null);
		meta.getJSONObject("_meta").put(META, "2025-11-25");
		HttpResponse<String> disagree = post(message("tools/list", meta), VERSION, "tools/list", null);
		assertEquals(400, disagree.statusCode());
		assertEquals(McpServer.HEADER_MISMATCH, errorCode(disagree));
	}

	/**
	 * Under a stateless header, a body with no _meta revision or no clientCapabilities is not served
	 * as legacy: 400 with -32602. A batch body is 400 with -32600.
	 */
	@Test
	public void testHttpMalformedStatelessRequests() throws Exception {
		startHttp();
		HttpResponse<String> noMeta = post(message("tools/list", null), VERSION, "tools/list", null);
		assertEquals(noMeta.body(), 400, noMeta.statusCode());
		assertEquals(McpServer.INVALID_PARAMS, errorCode(noMeta));

		JSONObject versionOnly = new JSONObject().put("_meta", new JSONObject().put(META, VERSION));
		HttpResponse<String> noCapabilities = post(message("tools/list", versionOnly), VERSION, "tools/list", null);
		assertEquals(400, noCapabilities.statusCode());
		assertEquals(McpServer.INVALID_PARAMS, errorCode(noCapabilities));

		String batch = new JSONArray().put(new JSONObject(message("tools/list", stateless(null)))).toString();
		HttpResponse<String> batched = post(batch, VERSION, "tools/list", null);
		assertEquals(400, batched.statusCode());
		assertEquals(McpServer.INVALID_REQUEST, errorCode(batched));
	}

	/** An unsupported revision in the header or in _meta is 400 with -32022; an unknown method is 404. */
	@Test
	public void testHttpUnsupportedVersionAndUnknownMethod() throws Exception {
		startHttp();
		HttpResponse<String> header = post(message("tools/list", null), "2099-01-01", "tools/list", null);
		assertEquals(400, header.statusCode());
		assertEquals(McpServer.UNSUPPORTED_PROTOCOL_VERSION, errorCode(header));

		JSONObject future = new JSONObject().put("_meta", new JSONObject().put(META, "2099-01-01"));
		HttpResponse<String> meta = post(message("tools/list", future), "2099-01-01", "tools/list", null);
		assertEquals(400, meta.statusCode());

		HttpResponse<String> unknown = post(message("frobnicate", stateless(null)), VERSION, "frobnicate", null);
		assertEquals(404, unknown.statusCode());
		assertEquals(McpServer.METHOD_NOT_FOUND, errorCode(unknown));
	}

	/** A legacy HTTP client (no 2026-07-28 header) is not asked for the new headers. */
	@Test
	public void testHttpLegacyClientNeedsNoNewHeaders() throws Exception {
		startHttp();
		HttpResponse<String> legacy = post(message("tools/list", null), "2025-11-25", null, null);
		assertEquals(200, legacy.statusCode());
		assertNull(new JSONObject(legacy.body()).getJSONObject("result").optString("resultType", null));
		HttpResponse<String> bare = post(message("ping", null), null, null, null);
		assertEquals(200, bare.statusCode());
	}
}
