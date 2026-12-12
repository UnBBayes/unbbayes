package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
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
 * The Streamable HTTP transport (#724) in process: a real {@link HttpTransport} on a free port,
 * driven by the JDK's HTTP client. Covers a client's whole conversation (initialize, tools/list,
 * open and query asia.net) and every refusal of the design: wrong path, method, token, origin,
 * content type, protocol revision, body size.
 */
public class HttpTransportTest {

	private static final String TOKEN = "test-token-0123456789";

	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private HttpTransport transport;
	private URI endpoint;
	private int nextId = 1;

	/** Starts a transport with these extra options (after --root and --http 0). */
	private void start(String... options) throws Exception {
		String[] args = new String[options.length + 4];
		args[0] = "--root";
		args[1] = Fixtures.root().toString();
		args[2] = "--http";
		args[3] = "0";
		System.arraycopy(options, 0, args, 4, options.length);
		ServerConfig config = ServerConfig.parse(args, Collections.<String, String>emptyMap());
		transport = new HttpTransport(new McpServer(Fixtures.tools(config), config), config);
		transport.start();
		endpoint = transport.endpoint();
	}

	@After
	public void stop() {
		if (transport != null) {
			transport.stop();
		}
	}

	private HttpRequest.Builder post(String body) {
		return HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(60))
				.header("Content-Type", "application/json")
				.header("Accept", "application/json, text/event-stream")
				.POST(HttpRequest.BodyPublishers.ofString(body));
	}

	private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private String message(String method, JSONObject params) {
		JSONObject message = new JSONObject().put("jsonrpc", "2.0").put("id", nextId++).put("method", method);
		return (params == null ? message : message.put("params", params)).toString();
	}

	/** Sends a request with the token and returns the JSON-RPC result, checking for 200. */
	private JSONObject call(String method, JSONObject params) throws Exception {
		HttpResponse<String> response = send(post(message(method, params)).header("Authorization", "Bearer " + TOKEN)
				.header(HttpTransport.PROTOCOL_HEADER, "2025-11-25"));
		assertEquals(response.body(), 200, response.statusCode());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
		JSONObject json = new JSONObject(response.body());
		assertTrue(response.body(), json.has("result"));
		return json.getJSONObject("result");
	}

	/** A client's whole conversation, as ChatGPT or claude.ai would have it through a tunnel. */
	@Test
	public void testConversation() throws Exception {
		start("--token", TOKEN);
		assertTrue(endpoint.toString(), endpoint.toString().matches("http://127\\.0\\.0\\.1:\\d+/mcp"));
		// initialize carries no MCP-Protocol-Version header yet
		HttpResponse<String> init = send(post(message("initialize", new JSONObject().put("protocolVersion",
				"2025-06-18").put("capabilities", new JSONObject()).put("clientInfo", new JSONObject().put("name", "t")
				.put("version", "1")))).header("Authorization", "Bearer " + TOKEN));
		assertEquals(init.body(), 200, init.statusCode());
		assertEquals("2025-06-18", new JSONObject(init.body()).getJSONObject("result").getString("protocolVersion"));
		// no session: the server does not mint an id
		assertFalse(init.headers().firstValue("Mcp-Session-Id").isPresent());

		// the initialized notification gets 202 and no body
		HttpResponse<String> notification = send(post(new JSONObject().put("jsonrpc", "2.0")
				.put("method", "notifications/initialized").toString()).header("Authorization", "Bearer " + TOKEN));
		assertEquals(202, notification.statusCode());
		assertEquals("", notification.body());

		JSONArray tools = call("tools/list", null).getJSONArray("tools");
		assertTrue(tools.toString(), tools.length() > 10);

		JSONObject opened = call("tools/call", new JSONObject().put("name", "open_network")
				.put("arguments", new JSONObject().put("path", "asia.net")));
		assertFalse(opened.toString(), opened.getBoolean("isError"));
		JSONObject query = call("tools/call", new JSONObject().put("name", "query").put("arguments",
				new JSONObject().put("evidence", new JSONObject().put("A", "yes")).put("targets", new JSONArray().put("T"))));
		assertFalse(query.toString(), query.getBoolean("isError"));
		// the same number as the stdio tests: P(tuberculosis | visited Asia) = 0.05
		assertEquals(0.05, query.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("posteriors")
				.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
	}

	@Test
	public void testTokenRequired() throws Exception {
		start("--token", TOKEN);
		HttpResponse<String> none = send(post(message("ping", null)));
		assertEquals(401, none.statusCode());
		assertTrue(none.headers().firstValue("WWW-Authenticate").orElse("").startsWith("Bearer"));
		assertEquals(401, send(post(message("ping", null)).header("Authorization", "Bearer wrong-token-0123456789"))
				.statusCode());
		assertEquals(401, send(post(message("ping", null)).header("Authorization", "Basic " + TOKEN)).statusCode());
		// the scheme name is case-insensitive (RFC 7235)
		assertEquals(200, send(post(message("ping", null)).header("Authorization", "bearer " + TOKEN)).statusCode());
	}

	@Test
	public void testNoAuth() throws Exception {
		start("--no-auth");
		assertEquals(200, send(post(message("ping", null))).statusCode());
	}

	/** DNS rebinding: a web page on another site must not reach the server through the browser. */
	@Test
	public void testOrigin() throws Exception {
		start("--no-auth", "--allow-origin", "https://chat.example.org");
		assertEquals(403, send(post(message("ping", null)).header("Origin", "https://evil.example.com")).statusCode());
		assertEquals(403, send(post(message("ping", null)).header("Origin", "null")).statusCode());
		assertEquals(403, send(post(message("ping", null)).header("Origin", "http://localhost.evil.example.com"))
				.statusCode());
		assertEquals(200, send(post(message("ping", null)).header("Origin", "http://localhost:6274")).statusCode());
		assertEquals(200, send(post(message("ping", null)).header("Origin", "http://127.0.0.1:3000")).statusCode());
		assertEquals(200, send(post(message("ping", null)).header("Origin", "https://Chat.Example.org")).statusCode());
	}

	/** The Origin check comes before the token check, so a refused page learns nothing about the token. */
	@Test
	public void testOriginCheckedBeforeToken() throws Exception {
		start("--token", TOKEN);
		assertEquals(403, send(post(message("ping", null)).header("Origin", "https://evil.example.com")).statusCode());
	}

	@Test
	public void testMethodsAndPaths() throws Exception {
		start("--no-auth");
		HttpResponse<String> get = send(HttpRequest.newBuilder(endpoint).GET());
		assertEquals(405, get.statusCode());
		assertEquals("POST", get.headers().firstValue("Allow").orElse(""));
		assertEquals(405, send(HttpRequest.newBuilder(endpoint).DELETE()).statusCode());
		assertEquals(404, send(HttpRequest.newBuilder(endpoint.resolve("/other")).POST(
				HttpRequest.BodyPublishers.ofString(message("ping", null))).header("Content-Type", "application/json"))
				.statusCode());
		assertEquals(404, send(HttpRequest.newBuilder(endpoint.resolve("/mcp/x")).GET()).statusCode());
	}

	@Test
	public void testContentType() throws Exception {
		start("--no-auth");
		assertEquals(415, send(HttpRequest.newBuilder(endpoint).header("Content-Type", "text/plain")
				.POST(HttpRequest.BodyPublishers.ofString(message("ping", null)))).statusCode());
		assertEquals(200, send(HttpRequest.newBuilder(endpoint).header("Content-Type", "application/json; charset=utf-8")
				.POST(HttpRequest.BodyPublishers.ofString(message("ping", null)))).statusCode());
	}

	@Test
	public void testProtocolHeader() throws Exception {
		start("--no-auth");
		HttpResponse<String> unknown = send(post(message("ping", null)).header(HttpTransport.PROTOCOL_HEADER, "1999-01-01"));
		assertEquals(400, unknown.statusCode());
		// -32022 UnsupportedProtocolVersion since #726 (it was -32600 before); the status is still 400
		assertEquals(McpServer.UNSUPPORTED_PROTOCOL_VERSION, new JSONObject(unknown.body()).getJSONObject("error").getInt("code"));
		for (String version : McpServer.SUPPORTED_VERSIONS) {
			assertEquals(version, 200, send(post(message("ping", null)).header(HttpTransport.PROTOCOL_HEADER, version))
					.statusCode());
		}
	}

	/** Malformed JSON-RPC is a 400 with the JSON-RPC error as the body. */
	@Test
	public void testMalformed() throws Exception {
		start("--no-auth");
		HttpResponse<String> parse = send(post("{not json"));
		assertEquals(400, parse.statusCode());
		assertEquals(McpServer.PARSE_ERROR, new JSONObject(parse.body()).getJSONObject("error").getInt("code"));
		// an unknown method is a normal JSON-RPC error, at HTTP 200
		HttpResponse<String> unknown = send(post(message("no/such/method", null)));
		assertEquals(200, unknown.statusCode());
		assertEquals(McpServer.METHOD_NOT_FOUND, new JSONObject(unknown.body()).getJSONObject("error").getInt("code"));
	}

	@Test
	public void testBodyLimit() throws Exception {
		start("--no-auth");
		StringBuilder big = new StringBuilder("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\",\"params\":{\"x\":\"");
		while (big.length() <= HttpTransport.MAX_BODY_BYTES) {
			big.append("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
		}
		big.append("\"}}");
		assertEquals(413, send(post(big.toString())).statusCode());
	}

	@Test
	public void testReadBodyStopsAtTheLimit() throws Exception {
		// a body that never ends: readBody must give up after the limit, not read forever
		final long[] served = {0};
		InputStream endless = new InputStream() {
			@Override
			public int read() {
				served[0]++;
				return 'x';
			}

			@Override
			public int read(byte[] b, int off, int len) {
				java.util.Arrays.fill(b, off, off + len, (byte) 'x');
				served[0] += len;
				return len;
			}
		};
		assertEquals(null, HttpTransport.readBody(endless));
		assertTrue("read " + served[0], served[0] <= HttpTransport.MAX_BODY_BYTES + 8192);
	}

	@Test(timeout = 30000)
	public void testEndlessBodyGets413AndTheConnectionCloses() throws Exception {
		start("--no-auth");
		try (Socket socket = new Socket(endpoint.getHost(), endpoint.getPort())) {
			socket.setSoTimeout(20000);
			OutputStream out = socket.getOutputStream();
			out.write(("POST /mcp HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\n"
					+ "Transfer-Encoding: chunked\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
			byte[] chunk = new byte[8192];
			java.util.Arrays.fill(chunk, (byte) 'x');
			byte[] header = (Integer.toHexString(chunk.length) + "\r\n").getBytes(StandardCharsets.US_ASCII);
			long sent = 0;
			try {
				// keep sending well past the limit; the server stops reading and closes the connection
				while (sent < 4L * HttpTransport.MAX_BODY_BYTES) {
					out.write(header);
					out.write(chunk);
					out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
					sent += chunk.length;
				}
			} catch (java.io.IOException closed) {
				// expected once the server has closed the connection
			}
			String status = new String(socket.getInputStream().readNBytes(12), StandardCharsets.US_ASCII);
			assertEquals("HTTP/1.1 413", status);
		}
	}

	@Test
	public void testRandomToken() {
		String token = HttpTransport.randomToken();
		assertNotNull(token);
		assertEquals(43, token.length());
		assertTrue(token, token.matches("[A-Za-z0-9_-]+"));
	}

	/** With an IPv6 loopback host, the endpoint's URL puts the address in brackets. */
	@Test
	public void testIpv6Endpoint() throws Exception {
		start("--no-auth", "--host", "::1");
		assertTrue(endpoint.toString(), endpoint.toString().startsWith("http://[::1]:"));
		assertEquals(200, send(post(message("ping", null))).statusCode());
	}
}
