package unbbayes.web.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpRecord;

/**
 * The MCP endpoint (#851) in the whole application: the token check, the tools through the
 * network service, and an MCP edit reaching the op log and the listeners that feed WebSocket clients.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.mcp.token=s3cret")
class McpEndpointTest {

	private static final String TOKEN = "s3cret";

	@Autowired
	private Environment environment;

	@Autowired
	private NetworkService networks;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> post(String token, String body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(
				"http://localhost:" + environment.getRequiredProperty("local.server.port") + "/mcp"))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private JSONObject rpc(String method, JSONObject params) throws Exception {
		HttpResponse<String> response = post(TOKEN, new JSONObject().put("jsonrpc", "2.0").put("id", 1)
				.put("method", method).put("params", params).toString());
		assertEquals(200, response.statusCode(), response.body());
		return new JSONObject(response.body());
	}

	private JSONObject tool(String name, JSONObject arguments) throws Exception {
		JSONObject result = rpc("tools/call", new JSONObject().put("name", name).put("arguments", arguments))
				.getJSONObject("result");
		return result.getJSONObject("structuredContent");
	}

	@Test
	void refusesACallWithoutTheTokenOrWithAWrongOne() throws Exception {
		String ping = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
		assertEquals(401, post(null, ping).statusCode());
		assertEquals(401, post("wrong", ping).statusCode());
		assertEquals(200, post(TOKEN, ping).statusCode());
	}

	@Test
	void aNotificationIsAcceptedWithNoBody() throws Exception {
		HttpResponse<String> response = post(TOKEN, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
		assertEquals(202, response.statusCode());
		assertTrue(response.body().isEmpty());
	}

	@Test
	void offersTheActionsWithoutTheFileOnesAndEveryToolButTheStartersTakesANetwork() throws Exception {
		JSONArray tools = rpc("tools/list", new JSONObject()).getJSONObject("result").getJSONArray("tools");
		List<String> names = new ArrayList<>();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			names.add(tool.getString("name"));
			boolean starter = tool.getString("name").endsWith("_network") && tool.getString("name").startsWith("new_")
					|| tool.getString("name").equals("create_network");
			assertEquals(!starter, tool.getJSONObject("inputSchema").getJSONObject("properties").has("network"),
					tool.getString("name"));
		}
		for (String refused : List.of("open_network", "save_network", "undo", "redo")) {
			assertFalse(names.contains(refused), refused);
		}
		assertTrue(names.contains("add_node") && names.contains("query") && names.contains("new_network"));
	}

	/** An agent builds a network by MCP: the op log has its ops under the agent author, and listeners hear them. */
	@Test
	void anMcpEditReachesTheOpLogAndTheListeners() throws Exception {
		List<OpRecord> heard = new ArrayList<>();
		networks.addListener(heard::add);

		JSONObject created = tool("new_network", new JSONObject().put("name", "Agent"));
		assertTrue(created.getBoolean("ok"), created.toString());
		String id = created.getString("network");
		assertTrue(tool("add_node", new JSONObject().put("network", id).put("name", "Rain")
				.put("states", new JSONArray().put("yes").put("no"))).getBoolean("ok"));

		// the op log holds both ops, authored by the agent
		List<OpRecord> log = networks.opsAfter(id, 0);
		assertEquals(2, log.size(), log.toString());
		assertTrue(log.stream().allMatch(r -> McpBackend.AUTHOR.equals(r.author())), log.toString());
		assertEquals("add_node", log.get(1).action());
		// and the listeners that broadcast to editors heard them
		assertTrue(heard.stream().anyMatch(r -> "add_node".equals(r.action()) && id.equals(r.networkId())), heard.toString());

		// a read sees the edit, and a network is a resource
		JSONObject described = tool("describe_network", new JSONObject().put("network", id));
		assertEquals("Rain", described.getJSONObject("data").getJSONArray("nodes").getJSONObject(0).getString("name"));
		JSONObject read = rpc("resources/read", new JSONObject().put("uri", "network://" + id));
		assertTrue(read.toString().contains("Rain"), read.toString());
	}

	@Test
	void aToolWithoutANetworkOrOnAnUnknownOneFailsWithAMessage() throws Exception {
		JSONObject missing = tool("describe_network", new JSONObject());
		assertFalse(missing.getBoolean("ok"));
		assertEquals("no_network", missing.getJSONObject("error").getString("code"));
		JSONObject unknown = tool("describe_network", new JSONObject().put("network", "nope"));
		assertFalse(unknown.getBoolean("ok"));
		assertEquals("no_network", unknown.getJSONObject("error").getString("code"));
	}
}
