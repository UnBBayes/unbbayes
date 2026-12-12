package unbbayes.mcp.reuse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.mcp.McpServer;
import unbbayes.mcp.ServerConfig;
import unbbayes.mcp.ToolBackend;

/**
 * {@link McpServer} runs on any {@link ToolBackend}, not only {@code McpTools} (#890). This test
 * lives in another package on purpose: it proves that the interface, the constructor and
 * {@code handleLine(String)} are public, as the web server (another module) needs them.
 */
public class StubBackendTest {

	/** A backend with one tool, "echo", that records its calls. */
	private static class Stub implements ToolBackend {
		final List<String> calls = new ArrayList<String>();

		public boolean has(String name) {
			return "echo".equals(name);
		}

		public JSONArray definitions() {
			return new JSONArray().put(new JSONObject().put("name", "echo").put("description", "stub")
					.put("inputSchema", new JSONObject().put("type", "object")));
		}

		public JSONObject call(String name, JSONObject arguments) {
			calls.add(name + " " + arguments);
			return new JSONObject().put("ok", true).put("said", arguments.optString("text"));
		}

		public JSONArray resources() {
			return new JSONArray();
		}

		public JSONArray resourceTemplates() {
			return new JSONArray();
		}

		public JSONObject readResource(String uri) {
			return null;
		}
	}

	private static Object handle(McpServer server, String method, JSONObject params) {
		JSONObject request = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method);
		return server.handleLine((params == null ? request : request.put("params", params)).toString());
	}

	@Test
	public void testListsAndCallsTheStubTool() throws IOException {
		Path root = Files.createTempDirectory("stub-backend");
		try {
			Stub stub = new Stub();
			McpServer server = new McpServer(stub, ServerConfig.of(root));

			JSONObject list = (JSONObject) handle(server, "tools/list", null);
			assertEquals("echo", list.getJSONObject("result").getJSONArray("tools").getJSONObject(0).getString("name"));

			JSONObject call = (JSONObject) handle(server, "tools/call",
					new JSONObject().put("name", "echo").put("arguments", new JSONObject().put("text", "hi")));
			JSONObject result = call.getJSONObject("result");
			assertEquals(false, result.getBoolean("isError"));
			assertEquals("hi", result.getJSONObject("structuredContent").getString("said"));
			assertEquals(1, stub.calls.size());

			// a tool the backend does not offer is refused by the protocol layer, before the backend
			JSONObject unknown = (JSONObject) handle(server, "tools/call", new JSONObject().put("name", "nope"));
			assertTrue(unknown.has("error"));
			assertEquals(1, stub.calls.size());

			// resources come from the backend too
			JSONObject read = (JSONObject) handle(server, "resources/read", new JSONObject().put("uri", "network://x"));
			assertTrue(read.has("error"));
		} finally {
			Files.deleteIfExists(root);
		}
	}
}
