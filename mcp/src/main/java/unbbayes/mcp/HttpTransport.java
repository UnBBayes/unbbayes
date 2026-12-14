package unbbayes.mcp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.json.JSONArray;
import org.json.JSONObject;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * The MCP <b>Streamable HTTP</b> transport (issue #724), for clients that take a URL instead of
 * starting a process: ChatGPT's custom MCP servers and claude.ai's custom connectors (through a
 * tunnel that adds HTTPS), the MCP Inspector, scripts.
 * <br/><br/>
 * One endpoint, {@value #PATH}, takes a JSON-RPC message per {@code POST} and hands it to the
 * same {@link McpServer#handleLine(String)} the stdio transport uses, so tools, limits and file
 * rules do not depend on the transport. Choices, from the design
 * ({@code docs/developer/mcp-server-design.md}, D1 and D4):
 * <ul>
 * <li>Every request gets one {@code application/json} response; there is no SSE stream, because
 * the server never sends requests or notifications of its own. Notifications and client
 * responses get {@code 202 Accepted}. {@code GET} and {@code DELETE} get {@code 405}.</li>
 * <li>No session: {@code Mcp-Session-Id} is optional in revision 2025-06-18 and 2025-11-25 and is
 * gone in 2026-07-28 (an incoming one is ignored, none is ever issued). All clients share the open
 * networks, as with stdio: one user per server.</li>
 * <li>Revision 2026-07-28 (#726): the {@code MCP-Protocol-Version} header must match
 * {@code params._meta["io.modelcontextprotocol/protocolVersion"]}, {@code Mcp-Method} must be
 * there and equal the method, and {@code Mcp-Name} must equal {@code params.name} (or
 * {@code params.uri}) for {@code tools/call}, {@code resources/read} and {@code prompts/get};
 * otherwise {@code 400} with error {@code -32020}. A body that lacks a required {@code _meta} field
 * (the revision, the client's capabilities) is {@code 400} with {@code -32602}; a batch (array)
 * body is {@code 400} with {@code -32600}, since the body must be a single message. An unsupported
 * revision is {@code 400} with {@code -32022}; an unknown method is {@code 404} with {@code -32601}.</li>
 * <li>An {@code Origin} header must be a loopback origin or one given with
 * {@code --allow-origin}, else {@code 403} (protection against DNS rebinding, required by the
 * spec).</li>
 * <li>A bearer token is required unless the server was started with {@code --no-auth}, which
 * {@link ServerConfig} allows only on a loopback address. It is compared in constant time.</li>
 * <li>Bodies over {@value #MAX_BODY_BYTES} bytes get {@code 413}; a body that is not
 * {@code application/json} gets {@code 415}; an {@code MCP-Protocol-Version} header the server
 * does not support gets {@code 400} with error {@code -32022}.</li>
 * <li>Tool calls run one at a time (they share the open networks); a small thread pool still lets
 * the server refuse bad requests while a long query runs.</li>
 * </ul>
 * The JDK's own {@code com.sun.net.httpserver} serves the requests, so the module still adds no
 * dependency.
 */
public final class HttpTransport {

	/** The one endpoint. */
	public static final String PATH = "/mcp";

	/** Largest request body, the same as the longest stdio line. */
	static final int MAX_BODY_BYTES = McpServer.MAX_LINE_BYTES;

	/** Header with the client's protocol revision, sent on every request after initialize. */
	static final String PROTOCOL_HEADER = "MCP-Protocol-Version";

	/** 2026-07-28: the JSON-RPC method, on every request. */
	static final String METHOD_HEADER = "Mcp-Method";

	/** 2026-07-28: the tool, prompt or resource named in params, on tools/call, prompts/get and resources/read. */
	static final String NAME_HEADER = "Mcp-Name";

	private static final SecureRandom RANDOM = new SecureRandom();

	private final McpServer server;
	private final ServerConfig config;
	/** Requests refused for a missing or wrong token, for the log. */
	private final java.util.concurrent.atomic.AtomicLong refusedTokens = new java.util.concurrent.atomic.AtomicLong();
	private HttpServer http;
	private ExecutorService executor;

	/**
	 * @param server the request handler shared with the stdio transport
	 * @param config gives the host, port, token and allowed origins
	 */
	public HttpTransport(McpServer server, ServerConfig config) {
		this.server = server;
		this.config = config;
	}

	/**
	 * Starts listening and returns at once; requests are served on background threads.
	 *
	 * @return the address actually bound (with the real port when {@code --http 0} was given)
	 * @throws IOException if the address cannot be bound (port in use, unknown host)
	 */
	public synchronized InetSocketAddress start() throws IOException {
		if (http != null) {
			throw new IllegalStateException("already started");
		}
		http = HttpServer.create(new InetSocketAddress(config.getHost(), config.getHttpPort()), 0);
		executor = Executors.newFixedThreadPool(4, runnable -> {
			Thread thread = new Thread(runnable, "unbbayes-mcp-http");
			thread.setDaemon(true);
			return thread;
		});
		http.setExecutor(executor);
		// "/" rather than PATH: the JDK matches contexts by prefix, and every other path must be a 404
		http.createContext("/", exchange -> {
			try {
				handle(exchange);
			} catch (RuntimeException e) {
				// the details go to the server's stderr only: a remote client must not see stack or class names
				e.printStackTrace();
				send(exchange, 500, McpServer.error(null, McpServer.INTERNAL_ERROR, "internal error"));
			} finally {
				exchange.close();
			}
		});
		http.start();
		return http.getAddress();
	}

	/** Stops listening, waiting at most a second for requests in progress. */
	public synchronized void stop() {
		if (http != null) {
			http.stop(1);
			executor.shutdownNow();
			http = null;
		}
	}

	/** @return the endpoint's URL, e.g. {@code http://127.0.0.1:8765/mcp}; only after {@link #start()} */
	public synchronized URI endpoint() {
		InetSocketAddress address = http.getAddress();
		String host = config.getHost().contains(":") ? "[" + config.getHost() + "]" : config.getHost();
		return URI.create("http://" + host + ":" + address.getPort() + PATH);
	}

	/** Answers one HTTP exchange; the checks run in the order the design gives them. */
	void handle(HttpExchange exchange) throws IOException {
		if (!PATH.equals(exchange.getRequestURI().getPath())) {
			sendPlain(exchange, 404, "not found: the MCP endpoint is " + PATH);
			return;
		}
		String origin = exchange.getRequestHeaders().getFirst("Origin");
		if (origin != null && !isAllowedOrigin(origin)) {
			System.err.println("unbbayes-mcp: refused a request from origin " + forLog(origin));
			sendPlain(exchange, 403, "origin not allowed (start the server with --allow-origin)");
			return;
		}
		String method = exchange.getRequestMethod();
		if (!"POST".equals(method)) {
			// no SSE stream (GET) and no session to end (DELETE)
			exchange.getResponseHeaders().set("Allow", "POST");
			sendPlain(exchange, 405, method + " is not supported; send JSON-RPC messages with POST");
			return;
		}
		if (!isAuthorized(exchange.getRequestHeaders().getFirst("Authorization"))) {
			logRefusedToken();
			exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer realm=\"unbbayes-mcp\"");
			sendPlain(exchange, 401, "missing or wrong bearer token (header Authorization: Bearer <token>)");
			return;
		}
		String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
		if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
			sendPlain(exchange, 415, "the body must be application/json");
			return;
		}
		String version = exchange.getRequestHeaders().getFirst(PROTOCOL_HEADER);
		if (version != null && !McpServer.ALL_VERSIONS.contains(version)) {
			send(exchange, 400, McpServer.unsupportedVersion(null, version));
			return;
		}
		byte[] body = readBody(exchange.getRequestBody());
		if (body == null) {
			// the rest of the body is never read: close the connection rather than drain it
			exchange.getResponseHeaders().set("Connection", "close");
			send(exchange, 413, McpServer.error(null, McpServer.INVALID_REQUEST, "body longer than " + MAX_BODY_BYTES
					+ " bytes"));
			return;
		}
		String text = new String(body, StandardCharsets.UTF_8);
		boolean stateless = McpServer.STATELESS_VERSIONS.contains(version);
		JSONObject refusal = stateless ? checkStatelessHeaders(exchange, version, text) : null;
		if (refusal != null) {
			send(exchange, 400, refusal);
			return;
		}
		Object response;
		// the tools share the open networks and are not thread-safe: one message at a time, as with stdio
		synchronized (server) {
			response = server.handleLine(text);
		}
		if (response == null) {
			// a notification, or a response from the client
			exchange.sendResponseHeaders(202, -1);
			return;
		}
		int status = isMalformed(response) ? 400 : 200;
		if (stateless && isError(response, McpServer.METHOD_NOT_FOUND)) {
			status = 404; // 2026-07-28: an unknown method is a 404 with the JSON-RPC error as the body
		} else if (isError(response, McpServer.UNSUPPORTED_PROTOCOL_VERSION)) {
			status = 400;
		}
		send(exchange, status, response);
	}

	/**
	 * The 2026-07-28 header rules: the version header agrees with {@code _meta}, {@code Mcp-Method}
	 * is present and equals the method, {@code Mcp-Name} equals the name or URI where it is required.
	 * It also refuses what the stateless revision makes malformed: a batch (array) body, and a
	 * request without the required {@code _meta} fields. A body that does not parse, a response
	 * from the client, or a message without a method is left to the JSON-RPC layer's own errors.
	 *
	 * @return the JSON-RPC error to send with 400, or null if the headers are right
	 */
	private static JSONObject checkStatelessHeaders(HttpExchange exchange, String version, String text) {
		Object message;
		try {
			message = new org.json.JSONTokener(text).nextValue();
		} catch (org.json.JSONException e) {
			return null;
		}
		if (message instanceof JSONArray) {
			// "The body of the HTTP POST MUST be a single JSON-RPC request or notification."
			return McpServer.error(null, McpServer.INVALID_REQUEST, "a batch is not allowed in revision " + version
					+ ": send one JSON-RPC message per POST");
		}
		if (!(message instanceof JSONObject) || !(((JSONObject) message).opt("method") instanceof String)) {
			return null;
		}
		JSONObject request = (JSONObject) message;
		Object id = request.opt("id");
		String method = request.getString("method");
		JSONObject params = request.optJSONObject("params");
		String inMeta = McpServer.statelessVersion(params);
		if (inMeta == null || !McpServer.hasClientCapabilities(params)) {
			// a required field missing: malformed, -32602 (Invalid params) with 400, not a legacy request
			return McpServer.error(id, McpServer.INVALID_PARAMS, "params._meta must have \""
					+ McpServer.META_PROTOCOL_VERSION + "\" and \"" + McpServer.META_CLIENT_CAPABILITIES
					+ "\" in revision " + version);
		}
		if (!inMeta.equals(version)) {
			return McpServer.error(id, McpServer.HEADER_MISMATCH, PROTOCOL_HEADER + " is " + version
					+ " but params._meta says " + inMeta);
		}
		String header = exchange.getRequestHeaders().getFirst(METHOD_HEADER);
		if (header == null || !header.equals(method)) {
			return McpServer.error(id, McpServer.HEADER_MISMATCH, METHOD_HEADER + " must be present and equal the method "
					+ method + (header == null ? "" : " (it is " + header + ")"));
		}
		String nameKey = "tools/call".equals(method) || "prompts/get".equals(method) ? "name"
				: "resources/read".equals(method) ? "uri" : null;
		if (nameKey != null) {
			String expected = params == null ? null : params.optString(nameKey, null);
			String name = exchange.getRequestHeaders().getFirst(NAME_HEADER);
			if (expected != null && !expected.equals(name)) {
				return McpServer.error(id, McpServer.HEADER_MISMATCH, NAME_HEADER + " must equal params." + nameKey
						+ " (" + expected + ")");
			}
		}
		return null;
	}

	private static boolean isError(Object response, int code) {
		if (!(response instanceof JSONObject)) {
			return false;
		}
		JSONObject error = ((JSONObject) response).optJSONObject("error");
		return error != null && error.optInt("code") == code;
	}

	/**
	 * A parse error or an invalid request with no id is the client's mistake at the HTTP level too,
	 * so it gets 400 with the JSON-RPC error as the body (the spec's advice).
	 */
	private static boolean isMalformed(Object response) {
		if (!(response instanceof JSONObject)) {
			return false;
		}
		JSONObject error = ((JSONObject) response).optJSONObject("error");
		if (error == null || !((JSONObject) response).isNull("id")) {
			return false;
		}
		int code = error.optInt("code");
		return code == McpServer.PARSE_ERROR || code == McpServer.INVALID_REQUEST;
	}

	/**
	 * @return true if the origin is a loopback one (any port, http or https), or one of the
	 * {@code --allow-origin} values. {@code "null"} (sandboxed pages, files) is refused.
	 */
	boolean isAllowedOrigin(String origin) {
		String normalised = origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin;
		normalised = normalised.toLowerCase(Locale.ROOT);
		if (config.getAllowedOrigins().contains(normalised)) {
			return true;
		}
		try {
			URI uri = new URI(normalised);
			String scheme = uri.getScheme();
			String host = uri.getHost();
			if (host == null || !("http".equals(scheme) || "https".equals(scheme))) {
				return false;
			}
			return host.equals("localhost") || host.equals("127.0.0.1") || host.equals("[::1]") || host.equals("::1");
		} catch (URISyntaxException e) {
			return false;
		}
	}

	/**
	 * Writes one line on stderr for a request with a missing or wrong token, never the token or the
	 * header given. A client that keeps guessing cannot flood the log: after the first ten, one line
	 * in a hundred.
	 */
	private void logRefusedToken() {
		long count = refusedTokens.incrementAndGet();
		if (count <= 10 || count % 100 == 0) {
			System.err.println("unbbayes-mcp: refused a request with a missing or wrong token (" + count + " so far)");
		}
	}

	/**
	 * @return a header value safe to print: at most 100 characters, with anything but printable
	 * ASCII shown as {@code ?}, so a client cannot fill or fake log lines
	 */
	static String forLog(String value) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < value.length() && i < 100; i++) {
			char c = value.charAt(i);
			out.append(c >= ' ' && c < 127 ? c : '?');
		}
		return value.length() > 100 ? out + "..." : out.toString();
	}

	/** @return true with {@code --no-auth}, or if the header is {@code Bearer <the token>} */
	boolean isAuthorized(String header) {
		String token = config.getToken();
		if (token == null) {
			return true;
		}
		if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
			return false;
		}
		byte[] given = header.substring(7).trim().getBytes(StandardCharsets.UTF_8);
		// constant time, so the token cannot be guessed one character at a time from response times
		return MessageDigest.isEqual(given, token.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Reads a request body, stopping as soon as it passes {@link #MAX_BODY_BYTES}. It never reads
	 * more than the limit plus one buffer, so a client that keeps sending cannot hold a worker
	 * thread; the caller answers 413 and closes the connection.
	 *
	 * @return the body, or null if it is longer than {@link #MAX_BODY_BYTES}
	 */
	static byte[] readBody(InputStream in) throws IOException {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = in.read(buffer)) > 0) {
			if (body.size() + read > MAX_BODY_BYTES) {
				return null;
			}
			body.write(buffer, 0, read);
		}
		return body.toByteArray();
	}

	private static void send(HttpExchange exchange, int status, Object json) throws IOException {
		byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static void sendPlain(HttpExchange exchange, int status, String text) throws IOException {
		byte[] bytes = (text + "\n").getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
		exchange.sendResponseHeaders(status, bytes.length);
		try (OutputStream out = exchange.getResponseBody()) {
			out.write(bytes);
		}
	}

	/** @return a random token of 32 bytes (256 bits), URL-safe Base64 without padding (43 characters) */
	static String randomToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}
}
