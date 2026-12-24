package unbbayes.web.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/**
 * Networks an agent creates over MCP follow the same rules as REST's (#1253 after #1263, #1283):
 * creating counts towards the caller's creation rate, and the creator gets the owner token that
 * delete and restore ask for. Two creations a minute here, so the third is refused.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.mcp.token=s3cret", "unbbayes.web.limits.create-per-minute=2",
				"unbbayes.web.limits.address.create-burst=2" })
class McpCreateRulesTest {

	@Autowired
	private Environment environment;

	@Autowired
	private NetworkService networks;

	private final HttpClient http = HttpClient.newHttpClient();

	/** Calls a tool and returns its structured result. */
	private JSONObject tool(String name, JSONObject arguments) throws Exception {
		String body = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call")
				.put("params", new JSONObject().put("name", name).put("arguments", arguments)).toString();
		HttpRequest request = HttpRequest.newBuilder(URI.create(
				"http://localhost:" + environment.getRequiredProperty("local.server.port") + "/mcp"))
				.header("Content-Type", "application/json").header("Authorization", "Bearer s3cret")
				.POST(HttpRequest.BodyPublishers.ofString(body)).build();
		HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode(), response.body());
		return new JSONObject(response.body()).getJSONObject("result").getJSONObject("structuredContent");
	}

	@Test
	void anMcpCreationGivesTheOwnerTokenAndCountsTowardsTheCreationRate() throws Exception {
		JSONObject first = tool("new_network", new JSONObject().put("name", "Agent_one"));
		assertTrue(first.getBoolean("ok"), first.toString());
		String id = first.getString("network");
		String token = first.getString(McpBackend.OWNER_TOKEN);
		assertFalse(token.isEmpty());

		// the token is the owner's: a wrong one is refused, this one deletes and restores
		assertEquals(NetworkService.NOT_OWNER, assertRefused(() -> networks.delete(id, null, "not-the-token")));
		assertTrue(networks.delete(id, null, token));
		assertTrue(networks.restore(id, token));

		assertTrue(tool("new_network", new JSONObject().put("name", "Agent_two")).getBoolean("ok"));

		// a third creation in the same minute, from the same address, is refused with the limit's code
		JSONObject third = tool("new_network", new JSONObject().put("name", "Agent_three"));
		assertFalse(third.getBoolean("ok"), third.toString());
		assertEquals(NetworkService.RATE_LIMITED, third.getJSONObject("error").getString("code"), third.toString());
		assertFalse(third.has(McpBackend.OWNER_TOKEN));
	}

	/** Runs a call that must be refused by a limit and returns the limit's code. */
	private static String assertRefused(Runnable call) {
		try {
			call.run();
		} catch (unbbayes.web.network.LimitExceededException e) {
			return e.getCode();
		}
		throw new AssertionError("expected a refusal");
	}
}
