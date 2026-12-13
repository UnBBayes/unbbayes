package unbbayes.mcp;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * What {@link McpServer} needs from whatever runs the tools: the protocol layer (JSON-RPC,
 * initialize, tools/list, tools/call, resources/*) lives in {@link McpServer}, the tools
 * themselves behind this interface.
 * <p>
 * {@link McpTools} is the backend of the stdio and {@code --http} servers: it keeps its own
 * in-process networks. The web server supplies another one, which routes every call through its
 * {@code NetworkService} (one executor per network, the operation log, broadcasts to the
 * WebSocket clients), so both reuse the same protocol code (#890).
 * <p>
 * Implementations must be safe to call from several threads, since a web server handles requests
 * concurrently. {@link #call(String, JSONObject)} never throws: failures come back as
 * {@code {"ok": false, "error": {...}}}.
 */
public interface ToolBackend {

	/** True if the tool is offered (it exists and, for instance with --read-only, is allowed). */
	boolean has(String name);

	/** The tool definitions for {@code tools/list}: name, description, input schema, annotations. */
	JSONArray definitions();

	/**
	 * Runs a tool.
	 *
	 * @param name      the tool; {@link #has(String)} was true for it
	 * @param arguments its arguments; null for none
	 * @return the tool's structured result, with {@code ok} true or false
	 */
	JSONObject call(String name, JSONObject arguments);

	/**
	 * The text the client shows the model about this server ({@code instructions} of initialize and discover).
	 * A backend whose tools differ (the web server has no files) overrides it.
	 */
	default String instructions() {
		return McpServer.INSTRUCTIONS;
	}

	/** The resources for {@code resources/list}, for example one per open network. */
	JSONArray resources();

	/** The resource templates for {@code resources/templates/list}. */
	JSONArray resourceTemplates();

	/** The resource's JSON for {@code resources/read}, or null if the URI names none. */
	JSONObject readResource(String uri);
}
