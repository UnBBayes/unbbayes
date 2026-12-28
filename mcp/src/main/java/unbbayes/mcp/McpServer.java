package unbbayes.mcp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * A minimal MCP server: JSON-RPC 2.0 over the stdio transport (one UTF-8 JSON message per line,
 * no embedded newlines) or, through {@link HttpTransport}, over Streamable HTTP, with the methods this server needs: {@code initialize},
 * {@code notifications/initialized}, {@code ping}, {@code tools/list}, {@code tools/call},
 * {@code resources/list}, {@code resources/templates/list} and {@code resources/read}.
 * <br/><br/>
 * Two protocol eras are served on the same transport, told apart per request (#726):
 * <ul>
 * <li><b>Legacy</b> (2024-11-05 to 2025-11-25): {@code initialize} first, results as before.</li>
 * <li><b>Stateless</b> (2026-07-28): no {@code initialize}, no session, no {@code ping}. Every
 * request carries {@code params._meta["io.modelcontextprotocol/protocolVersion"]}; {@code server/discover}
 * is mandatory; every result has {@code resultType}; the list and read results also have
 * {@code ttlMs} and {@code cacheScope}; each result's {@code _meta} names the server.</li>
 * </ul>
 * A request is stateless when its {@code _meta} names a protocol version, else legacy. Requests
 * are handled one at a time, in the order they arrive.
 */
public class McpServer {

	/**
	 * The newest revision this server supports, offered when the client asks for one it does not
	 * know. Written against 2025-06-18 (#138); 2025-11-25 changes nothing this server uses (#724).
	 */
	public static final String PROTOCOL_VERSION = "2025-11-25";

	/**
	 * Revisions whose tool messages are the same for this server; the client's choice is echoed.
	 * Also the values the HTTP transport accepts in the MCP-Protocol-Version header.
	 */
	static final List<String> SUPPORTED_VERSIONS = Arrays.asList("2025-11-25", "2025-06-18", "2025-03-26",
			"2024-11-05");

	/** The stateless revision (#726): no initialize, no sessions, server/discover, resultType. */
	public static final String STATELESS_VERSION = "2026-07-28";

	/** Revisions announced by server/discover and accepted in a request's {@code _meta}. */
	static final List<String> STATELESS_VERSIONS = Arrays.asList(STATELESS_VERSION);

	/** Every revision the HTTP header may name: the stateless ones and the legacy ones. */
	static final List<String> ALL_VERSIONS = Arrays.asList(STATELESS_VERSION, "2025-11-25", "2025-06-18",
			"2025-03-26", "2024-11-05");

	/** Key in a request's {@code params._meta} with the revision the client uses (required in 2026-07-28). */
	static final String META_PROTOCOL_VERSION = "io.modelcontextprotocol/protocolVersion";
	/** Key in a request's {@code params._meta} with the client's capabilities (required in 2026-07-28). */
	static final String META_CLIENT_CAPABILITIES = "io.modelcontextprotocol/clientCapabilities";
	/** Key in a result's {@code _meta} with the server's name and version. */
	static final String META_SERVER_INFO = "io.modelcontextprotocol/serverInfo";

	/**
	 * How long a client may reuse a list or discover result, in milliseconds. Tools are fixed for
	 * the life of the server, so an hour; the resource list changes as networks open, so it is
	 * stale at once.
	 */
	static final long TOOLS_TTL_MS = 3600000L;

	public static final String SERVER_NAME = "unbbayes-mcp";
	public static final String SERVER_VERSION = "1.1.0-SNAPSHOT";

	static final int PARSE_ERROR = -32700;
	static final int INVALID_REQUEST = -32600;
	static final int METHOD_NOT_FOUND = -32601;
	static final int INVALID_PARAMS = -32602;
	static final int INTERNAL_ERROR = -32603;
	/** A header disagrees with the request body, or a required one is missing (2026-07-28, HTTP 400). */
	static final int HEADER_MISMATCH = -32020;
	/** The revision in {@code _meta} is not supported (2026-07-28); data has supported and requested. */
	static final int UNSUPPORTED_PROTOCOL_VERSION = -32022;
	/** "Resource not found" of the MCP specification (resources/read). */
	static final int RESOURCE_NOT_FOUND = -32002;

	/** Longest message read, in bytes; longer lines are refused (a guard against memory exhaustion). */
	static final int MAX_LINE_BYTES = 4 * 1024 * 1024;

	/**
	 * What the client shows the model first (#1495). It says when to use UnBBayes before how: a model that
	 * answers a base-rate question in its head makes no tool call at all.
	 */
	static final String INSTRUCTIONS = "Use UnBBayes whenever a question needs a probability, and do not work it out"
			+ " yourself: base rates, a diagnostic or screening test (mammogram, drug test, rare disease), the risk"
			+ " from several factors, updating a belief when new evidence arrives, explaining away, or a decision"
			+ " under uncertainty. It builds and queries Bayesian networks with exact inference. The shortest path:"
			+ " create_network builds a whole network (variables, causes and probability tables) in one call, then"
			+ " query with the evidence. Or open a .net, .dne or .xml file inside the allowed folders with"
			+ " open_network, or build step by step: new_network, add_node, add_edge, set_cpt. Every number you give"
			+ " a probability table comes from the user, a file or a source you name: ask for the numbers you do not"
			+ " have, and never invent them. Say where each table's numbers come from with set_cpt's source (data,"
			+ " literature, llm, user), reference and range; set_cpt_from_counts takes counts such as a SQL GROUP BY."
			+ " Then run check_network and query with evidence. describe_network shows what is there; batch runs"
			+ " several build steps as one. Every number in your answer comes from UnBBayes: quote the numbers the"
			+ " tools return and do not compute your own. " + McpTools.DATA_NOTICE;

	private final ToolBackend tools;
	private final ServerConfig config;
	/** The record of tool calls, or null: none is kept (#1981). */
	private CallLog callLog;
	/** For the record: each tool's argument names. Empty without a record. */
	private Map<String, Set<String>> argumentNames = Collections.emptyMap();

	/**
	 * @param tools  the tool backend: {@link McpTools} for stdio and HTTP, or another one, such as
	 *               the web server's (#890)
	 * @param config the server's limits and allowed folders
	 */
	public McpServer(ToolBackend tools, ServerConfig config) {
		this.tools = tools;
		this.config = config;
	}

	/**
	 * Records every tool call in {@code log}. Only {@link McpMain} turns it on, from the user's options: a server that
	 * embeds this class, such as the web server, keeps no record.
	 *
	 * @param log the log, or null for none
	 * @return this server
	 */
	McpServer withCallLog(CallLog log) {
		this.argumentNames = log == null ? Collections.emptyMap() : argumentNamesByTool();
		this.callLog = log;
		return this;
	}

	private void log(String tool, JSONObject arguments, String error, long startNanos) {
		if (callLog != null) {
			long millis = (System.nanoTime() - startNanos) / 1_000_000L;	// first: the log's own work isn't the tool's time
			callLog.add(tool, arguments, argumentNames.getOrDefault(tool, Collections.emptySet()), error, millis);
		}
	}

	/** The names of the arguments of every tool, from the definitions; the tools are fixed while the server runs. */
	private Map<String, Set<String>> argumentNamesByTool() {
		Map<String, Set<String>> names = new HashMap<>();
		JSONArray definitions = tools.definitions();
		for (int i = 0; i < definitions.length(); i++) {
			JSONObject known = definitions.getJSONObject(i).getJSONObject("inputSchema").optJSONObject("properties");
			names.put(definitions.getJSONObject(i).getString("name"), known == null ? Collections.emptySet() : known.keySet());
		}
		return names;
	}

	/** Reads messages until the input ends, writing each response on its own line. */
	public void serve(InputStream in, OutputStream out) throws IOException {
		System.err.println("unbbayes-mcp " + SERVER_VERSION + ": serving on stdio; allowed folders " + config.getRoots());
		LineReader reader = new LineReader(in);
		String line;
		while ((line = reader.readLine()) != null) {
			if (line == LineReader.TOO_LONG) {
				write(out, error(JSONObject.NULL, INVALID_REQUEST, "message longer than " + MAX_LINE_BYTES + " bytes"));
				continue;
			}
			if (line.trim().isEmpty()) {
				continue;
			}
			Object response = handleLine(line);
			if (response != null) {
				write(out, response);
			}
		}
	}

	private static void write(OutputStream out, Object message) throws IOException {
		// org.json escapes control characters, so the text has no line break
		byte[] bytes = (message.toString() + "\n").getBytes(StandardCharsets.UTF_8);
		synchronized (out) {
			out.write(bytes);
			out.flush();
		}
	}

	/**
	 * Handles one JSON-RPC message (or batch) given as text, the entry point for any transport,
	 * such as a web controller passing a request body. Never throws: bad input gets an error response.
	 *
	 * @param line the message, one JSON text
	 * @return the response (a JSONObject, or a JSONArray for a batch), or null if there is none
	 */
	public Object handleLine(String line) {
		Object message;
		try {
			message = new JSONTokener(line).nextValue();
		} catch (JSONException e) {
			return error(JSONObject.NULL, PARSE_ERROR, "parse error: " + e.getMessage());
		}
		if (message instanceof JSONArray) {
			// batches were dropped in 2025-06-18 but are cheap to accept for older clients
			JSONArray batch = (JSONArray) message;
			if (batch.length() == 0) {
				return error(JSONObject.NULL, INVALID_REQUEST, "empty batch");
			}
			JSONArray responses = new JSONArray();
			for (int i = 0; i < batch.length(); i++) {
				JSONObject response = handle(batch.get(i));
				if (response != null) {
					responses.put(response);
				}
			}
			return responses.length() == 0 ? null : responses;
		}
		return handle(message);
	}

	/** @return the response, or null for a notification or a response from the client */
	JSONObject handle(Object message) {
		if (!(message instanceof JSONObject)) {
			return error(JSONObject.NULL, INVALID_REQUEST, "a JSON-RPC message must be an object");
		}
		JSONObject request = (JSONObject) message;
		boolean hasId = request.has("id");
		Object id = request.opt("id");
		if (!"2.0".equals(request.opt("jsonrpc"))) {
			return hasId ? error(id, INVALID_REQUEST, "jsonrpc must be \"2.0\"") : null;
		}
		Object method = request.opt("method");
		if (!(method instanceof String)) {
			if (request.has("result") || request.has("error")) {
				return null; // a response to a request of ours: this server sends none
			}
			return error(hasId ? id : JSONObject.NULL, INVALID_REQUEST, "method is missing");
		}
		if (!hasId) {
			// notifications/initialized, notifications/cancelled, ...: nothing to answer
			return null;
		}
		JSONObject params = request.optJSONObject("params");
		String requested = statelessVersion(params);
		if (requested != null && !STATELESS_VERSIONS.contains(requested)) {
			return unsupportedVersion(id, requested);
		}
		boolean stateless = requested != null;
		if (stateless && !hasClientCapabilities(params)) {
			// 2026-07-28: a request missing a required _meta field is malformed (-32602; 400 over HTTP)
			return error(id, INVALID_PARAMS, "params._meta[\"" + META_CLIENT_CAPABILITIES + "\"] is required in revision "
					+ requested);
		}
		try {
			switch ((String) method) {
			case "initialize":
				// stateless clients never send it; a legacy one gets the handshake
				return result(id, initialize(params));
			case "server/discover":
				return stateless ? result(id, discover()) : error(id, METHOD_NOT_FOUND, "method not found: " + method
						+ " (it belongs to revision " + STATELESS_VERSION + ": send params._meta[\"" + META_PROTOCOL_VERSION + "\"])");
			case "ping":
				// removed in 2026-07-28
				return stateless ? error(id, METHOD_NOT_FOUND, "method not found: ping (removed in " + STATELESS_VERSION + ")")
						: result(id, new JSONObject());
			case "tools/list":
				return result(id, complete(stateless, new JSONObject().put("tools", tools.definitions()), TOOLS_TTL_MS, "public"));
			case "tools/call":
				return callTool(id, params, stateless);
			case "resources/list":
				return result(id, complete(stateless, new JSONObject().put("resources", tools.resources()), 0, "private"));
			case "resources/templates/list":
				return result(id, complete(stateless, new JSONObject().put("resourceTemplates", tools.resourceTemplates()),
						TOOLS_TTL_MS, "public"));
			case "resources/read":
				return readResource(id, params, stateless);
			case "prompts/list":
				return result(id, complete(stateless, new JSONObject().put("prompts", McpPrompts.list()), TOOLS_TTL_MS, "public"));
			case "prompts/get":
				return getPrompt(id, params, stateless);
			default:
				return error(id, METHOD_NOT_FOUND, "method not found: " + method);
			}
		} catch (RuntimeException e) {
			// details on stderr only; the message the client gets names no class or stack
			e.printStackTrace();
			return error(id, INTERNAL_ERROR, "internal error (details on the server's stderr)");
		}
	}

	/**
	 * @param params a request's params, or null
	 * @return the revision named in {@code params._meta}, which marks a stateless request; null for a legacy one
	 */
	static String statelessVersion(JSONObject params) {
		JSONObject meta = params == null ? null : params.optJSONObject("_meta");
		return meta == null || !(meta.opt(META_PROTOCOL_VERSION) instanceof String) ? null
				: meta.getString(META_PROTOCOL_VERSION);
	}

	/** @return true if {@code params._meta} has the client's capabilities, as an object */
	static boolean hasClientCapabilities(JSONObject params) {
		JSONObject meta = params == null ? null : params.optJSONObject("_meta");
		return meta != null && meta.optJSONObject(META_CLIENT_CAPABILITIES) != null;
	}

	/** The error for a stateless request that names a revision this server does not speak. */
	static JSONObject unsupportedVersion(Object id, String requested) {
		JSONObject response = error(id, UNSUPPORTED_PROTOCOL_VERSION, "unsupported protocol version " + requested
				+ "; supported: " + STATELESS_VERSIONS);
		response.getJSONObject("error").put("data", new JSONObject().put("supported", new JSONArray(STATELESS_VERSIONS))
				.put("requested", requested));
		return response;
	}

	/**
	 * Marks a result as finished for a stateless client: {@code resultType}, the cache hints, and
	 * the server's identity in {@code _meta}. A legacy client gets the result untouched.
	 *
	 * @param ttlMs      how long the result may be reused, in milliseconds
	 * @param cacheScope {@code public} (no user data) or {@code private}
	 */
	private static JSONObject complete(boolean stateless, JSONObject result, long ttlMs, String cacheScope) {
		if (stateless) {
			result.put("resultType", "complete").put("ttlMs", ttlMs).put("cacheScope", cacheScope);
			serverInfoMeta(result);
		}
		return result;
	}

	private static void serverInfoMeta(JSONObject result) {
		result.put("_meta", new JSONObject().put(META_SERVER_INFO,
				new JSONObject().put("name", SERVER_NAME).put("version", SERVER_VERSION)));
	}

	/** The result of {@code server/discover}: what a stateless client needs instead of {@code initialize}. */
	private JSONObject discover() {
		JSONObject result = new JSONObject().put("supportedVersions", new JSONArray(STATELESS_VERSIONS))
				.put("capabilities", capabilities()).put("instructions", tools.instructions());
		return complete(true, result, TOOLS_TTL_MS, "public");
	}

	private static JSONObject capabilities() {
		return new JSONObject().put("tools", new JSONObject().put("listChanged", false))
				.put("prompts", new JSONObject().put("listChanged", false))
				// no notifications are sent: the list changes as networks are opened, without notice
				.put("resources", new JSONObject().put("subscribe", false).put("listChanged", false));
	}

	private JSONObject initialize(JSONObject params) {
		String requested = params == null ? null : params.optString("protocolVersion", null);
		String version = SUPPORTED_VERSIONS.contains(requested) ? requested : PROTOCOL_VERSION;
		return new JSONObject()
				.put("protocolVersion", version)
				.put("capabilities", capabilities())
				.put("serverInfo", new JSONObject().put("name", SERVER_NAME).put("title", "UnBBayes")
						.put("version", SERVER_VERSION))
				.put("instructions", tools.instructions());
	}

	private JSONObject callTool(Object id, JSONObject params, boolean stateless) {
		if (params == null || !(params.opt("name") instanceof String)) {
			return error(id, INVALID_PARAMS, "tools/call needs params.name");
		}
		String name = params.getString("name");
		long start = System.nanoTime();
		if (!tools.has(name)) {
			log(name, null, "unknown_tool", start);
			return error(id, INVALID_PARAMS, "unknown tool: " + name);
		}
		Object arguments = params.opt("arguments");
		if (arguments != null && arguments != JSONObject.NULL && !(arguments instanceof JSONObject)) {
			log(name, null, "invalid_arguments", start);
			return error(id, INVALID_PARAMS, "params.arguments must be an object");
		}
		JSONObject given = arguments instanceof JSONObject ? (JSONObject) arguments : null;
		// the action layer never throws: failures come back as {"ok": false, "error": {...}}
		JSONObject structured = tools.call(name, given);
		boolean ok = structured.optBoolean("ok", false);
		JSONObject failure = ok ? null : structured.optJSONObject("error");
		log(name, given, ok ? null : failure == null ? "error" : failure.optString("code", "error"), start);
		JSONObject result = new JSONObject()
				.put("content", new JSONArray().put(text(structured.toString())))
				.put("structuredContent", structured)
				.put("isError", !ok);
		if (stateless) {
			// a tool result is not cacheable: resultType and the server's identity only
			result.put("resultType", "complete");
			serverInfoMeta(result);
		}
		if (!ok) {
			System.err.println("unbbayes-mcp: " + name + ": " + (failure == null ? structured : failure.optString("code")
					+ ": " + failure.optString("message")));
		}
		return result(id, result);
	}

	private JSONObject getPrompt(Object id, JSONObject params, boolean stateless) {
		if (params == null || !(params.opt("name") instanceof String)) {
			return error(id, INVALID_PARAMS, "prompts/get needs params.name");
		}
		String name = params.getString("name");
		if (!McpPrompts.has(name)) {
			return error(id, INVALID_PARAMS, "unknown prompt: " + name + " (see prompts/list)");
		}
		Object arguments = params.opt("arguments");
		if (arguments != null && arguments != JSONObject.NULL && !(arguments instanceof JSONObject)) {
			return error(id, INVALID_PARAMS, "params.arguments must be an object");
		}
		String[] missing = new String[1];
		JSONObject prompt = McpPrompts.get(name, arguments instanceof JSONObject ? (JSONObject) arguments : null, missing);
		if (prompt == null) {
			return error(id, INVALID_PARAMS, "prompt " + name + " needs the argument '" + missing[0] + "'");
		}
		return result(id, complete(stateless, prompt, TOOLS_TTL_MS, "public"));
	}

	private JSONObject readResource(Object id, JSONObject params, boolean stateless) {
		if (params == null || !(params.opt("uri") instanceof String)) {
			return error(id, INVALID_PARAMS, "resources/read needs params.uri");
		}
		String uri = params.getString("uri");
		JSONObject summary = tools.readResource(uri);
		if (summary == null) {
			JSONObject response = error(id, RESOURCE_NOT_FOUND, "resource not found: " + uri
					+ " (network://{id} with the id of an open network; see resources/list)");
			response.getJSONObject("error").put("data", new JSONObject().put("uri", uri));
			return response;
		}
		// a network's summary changes with every edit: stale at once
		return result(id, complete(stateless, new JSONObject().put("contents", new JSONArray().put(new JSONObject()
				.put("uri", uri).put("mimeType", McpTools.RESOURCE_MIME_TYPE).put("text", summary.toString()))),
				0, "private"));
	}

	private static JSONObject text(String text) {
		return new JSONObject().put("type", "text").put("text", text);
	}

	private static JSONObject result(Object id, JSONObject result) {
		return new JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", result);
	}

	static JSONObject error(Object id, int code, String message) {
		return new JSONObject().put("jsonrpc", "2.0").put("id", id == null ? JSONObject.NULL : id)
				.put("error", new JSONObject().put("code", code).put("message", message));
	}

	/** Reads UTF-8 lines of at most {@link #MAX_LINE_BYTES} bytes, without buffering past the need. */
	static final class LineReader {
		/** Returned (by identity) for a line that was too long and skipped. */
		static final String TOO_LONG = new String("<too long>");

		private final InputStream in;
		private final byte[] buffer = new byte[8192];
		private int position;
		private int limit;

		LineReader(InputStream in) {
			this.in = in;
		}

		String readLine() throws IOException {
			ByteArrayOutputStream line = new ByteArrayOutputStream();
			boolean tooLong = false;
			while (true) {
				if (position >= limit) {
					limit = in.read(buffer);
					position = 0;
					if (limit <= 0) {
						limit = 0;
						if (line.size() == 0 && !tooLong) {
							return null;
						}
						break;
					}
				}
				byte b = buffer[position++];
				if (b == '\n') {
					break;
				}
				if (tooLong) {
					continue;
				}
				line.write(b);
				if (line.size() > MAX_LINE_BYTES) {
					tooLong = true;
					line.reset();
				}
			}
			if (tooLong) {
				return TOO_LONG;
			}
			String text = new String(line.toByteArray(), StandardCharsets.UTF_8);
			return text.endsWith("\r") ? text.substring(0, text.length() - 1) : text;
		}
	}
}
