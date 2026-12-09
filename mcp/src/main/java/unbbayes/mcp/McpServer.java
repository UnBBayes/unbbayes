package unbbayes.mcp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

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
 * Requests are handled one at a time, in the order they arrive.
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

	public static final String SERVER_NAME = "unbbayes-mcp";
	public static final String SERVER_VERSION = "0.2.0-SNAPSHOT";

	static final int PARSE_ERROR = -32700;
	static final int INVALID_REQUEST = -32600;
	static final int METHOD_NOT_FOUND = -32601;
	static final int INVALID_PARAMS = -32602;
	static final int INTERNAL_ERROR = -32603;
	/** "Resource not found" of the MCP specification (resources/read). */
	static final int RESOURCE_NOT_FOUND = -32002;

	/** Longest message read, in bytes; longer lines are refused (a guard against memory exhaustion). */
	static final int MAX_LINE_BYTES = 4 * 1024 * 1024;

	private static final String INSTRUCTIONS = "UnBBayes builds and queries Bayesian networks with exact"
			+ " inference. Use it whenever a question needs a probability: diagnosis, base rates, explaining away,"
			+ " decisions under uncertainty. Open a .net, .dne or .xml file inside the allowed folders with"
			+ " open_network, or build one: create_network builds a whole network in one call (or step by step:"
			+ " new_network, add_node, add_edge, set_cpt). Ask the user for numbers you do not have; never invent"
			+ " them. Say where each table's numbers come from with set_cpt's source (data, literature, llm, user),"
			+ " reference and range; set_cpt_from_counts takes counts such as a SQL GROUP BY. Then run"
			+ " check_network and query with evidence. describe_network shows what is there;"
			+ " batch runs several build steps as one. Every number comes from UnBBayes: quote the numbers the"
			+ " tools return and do not compute your own. " + McpTools.DATA_NOTICE;

	private final ToolBackend tools;
	private final ServerConfig config;

	/**
	 * @param tools  the tool backend: {@link McpTools} for stdio and HTTP, or another one, such as
	 *               the web server's (#890)
	 * @param config the server's limits and allowed folders
	 */
	public McpServer(ToolBackend tools, ServerConfig config) {
		this.tools = tools;
		this.config = config;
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
		try {
			switch ((String) method) {
			case "initialize":
				return result(id, initialize(params));
			case "ping":
				return result(id, new JSONObject());
			case "tools/list":
				return result(id, new JSONObject().put("tools", tools.definitions()));
			case "tools/call":
				return callTool(id, params);
			case "resources/list":
				return result(id, new JSONObject().put("resources", tools.resources()));
			case "resources/templates/list":
				return result(id, new JSONObject().put("resourceTemplates", tools.resourceTemplates()));
			case "resources/read":
				return readResource(id, params);
			default:
				return error(id, METHOD_NOT_FOUND, "method not found: " + method);
			}
		} catch (RuntimeException e) {
			// details on stderr only; the message the client gets names no class or stack
			e.printStackTrace();
			return error(id, INTERNAL_ERROR, "internal error (details on the server's stderr)");
		}
	}

	private JSONObject initialize(JSONObject params) {
		String requested = params == null ? null : params.optString("protocolVersion", null);
		String version = SUPPORTED_VERSIONS.contains(requested) ? requested : PROTOCOL_VERSION;
		return new JSONObject()
				.put("protocolVersion", version)
				.put("capabilities", new JSONObject().put("tools", new JSONObject().put("listChanged", false))
						// no notifications are sent: the list changes as networks are opened, without notice
						.put("resources", new JSONObject().put("subscribe", false).put("listChanged", false)))
				.put("serverInfo", new JSONObject().put("name", SERVER_NAME).put("title", "UnBBayes")
						.put("version", SERVER_VERSION))
				.put("instructions", INSTRUCTIONS);
	}

	private JSONObject callTool(Object id, JSONObject params) {
		if (params == null || !(params.opt("name") instanceof String)) {
			return error(id, INVALID_PARAMS, "tools/call needs params.name");
		}
		String name = params.getString("name");
		if (!tools.has(name)) {
			return error(id, INVALID_PARAMS, "unknown tool: " + name);
		}
		Object arguments = params.opt("arguments");
		if (arguments != null && arguments != JSONObject.NULL && !(arguments instanceof JSONObject)) {
			return error(id, INVALID_PARAMS, "params.arguments must be an object");
		}
		// the action layer never throws: failures come back as {"ok": false, "error": {...}}
		JSONObject structured = tools.call(name, arguments instanceof JSONObject ? (JSONObject) arguments : null);
		boolean ok = structured.optBoolean("ok", false);
		JSONObject result = new JSONObject()
				.put("content", new JSONArray().put(text(structured.toString())))
				.put("structuredContent", structured)
				.put("isError", !ok);
		if (!ok) {
			JSONObject error = structured.optJSONObject("error");
			System.err.println("unbbayes-mcp: " + name + ": " + (error == null ? structured : error.optString("code")
					+ ": " + error.optString("message")));
		}
		return result(id, result);
	}

	private JSONObject readResource(Object id, JSONObject params) {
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
		return result(id, new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("uri", uri)
				.put("mimeType", McpTools.RESOURCE_MIME_TYPE).put("text", summary.toString()))));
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
