package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** prompts/list and prompts/get (issue #1012), in process. */
public class McpPromptsTest {

	private final McpTools tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));
	private final McpServer server = new McpServer(tools, ServerConfig.of(Fixtures.root()));

	private JSONObject send(String method, JSONObject params) {
		JSONObject request = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method);
		return (JSONObject) server.handleLine((params == null ? request : request.put("params", params)).toString());
	}

	private String textOf(JSONObject response) {
		return response.getJSONObject("result").getJSONArray("messages").getJSONObject(0).getJSONObject("content").getString("text");
	}

	@Test
	public void listNamesTheThreePrompts() {
		JSONArray prompts = send("prompts/list", null).getJSONObject("result").getJSONArray("prompts");
		Set<String> names = new HashSet<>();
		for (int i = 0; i < prompts.length(); i++) {
			JSONObject prompt = prompts.getJSONObject(i);
			names.add(prompt.getString("name"));
			assertFalse(prompt.getString("description").isEmpty());
			assertTrue(prompt.getJSONArray("arguments").length() >= 1);
		}
		assertEquals(Set.of("build_network", "explain_belief", "compare_decisions"), names);
	}

	@Test
	public void initializeAdvertisesPrompts() {
		JSONObject result = send("initialize", new JSONObject()).getJSONObject("result");
		assertFalse(result.getJSONObject("capabilities").getJSONObject("prompts").getBoolean("listChanged"));
	}

	@Test
	public void getExpandsTheArguments() {
		String text = textOf(send("prompts/get", new JSONObject().put("name", "build_network")
				.put("arguments", new JSONObject().put("description", "a car that will not start"))));
		assertTrue(text, text.contains("a car that will not start"));
		assertTrue(text, text.contains(McpPrompts.RULES));
		String explain = textOf(send("prompts/get", new JSONObject().put("name", "explain_belief")
				.put("arguments", new JSONObject().put("network", "asia.net").put("node", "Cancer"))));
		assertTrue(explain, explain.contains("'Cancer'") && explain.contains("'asia.net'"));
		String compare = textOf(send("prompts/get", new JSONObject().put("name", "compare_decisions")
				.put("arguments", new JSONObject().put("network", "oil.net").put("evidence", "Test = positive"))));
		assertTrue(compare, compare.contains("Test = positive"));
		assertTrue(textOf(send("prompts/get", new JSONObject().put("name", "compare_decisions")
				.put("arguments", new JSONObject().put("network", "oil.net")))).contains("expected_utilities"));
	}

	@Test
	public void getRefusesAnUnknownPromptAndAMissingArgument() {
		JSONObject unknown = send("prompts/get", new JSONObject().put("name", "nope"));
		assertEquals(-32602, unknown.getJSONObject("error").getInt("code"));
		JSONObject missing = send("prompts/get", new JSONObject().put("name", "explain_belief")
				.put("arguments", new JSONObject().put("network", "asia.net")));
		assertEquals(-32602, missing.getJSONObject("error").getInt("code"));
		assertTrue(missing.getJSONObject("error").getString("message").contains("'node'"));
		assertEquals(-32602, send("prompts/get", null).getJSONObject("error").getInt("code"));
		assertEquals(-32602, send("prompts/get", new JSONObject().put("name", "build_network").put("arguments", "x"))
				.getJSONObject("error").getInt("code"));
	}

	/** Every tool a prompt text names exists, so a rename cannot leave a prompt pointing at nothing. */
	@Test
	public void everyToolNamedInAPromptExists() {
		Pattern word = Pattern.compile("\\b([a-z]+(?:_[a-z]+)+)\\b");
		for (String name : new String[] { "build_network", "explain_belief", "compare_decisions" }) {
			String text = textOf(send("prompts/get", new JSONObject().put("name", name).put("arguments",
					new JSONObject().put("description", "x").put("network", "n").put("node", "N"))));
			Matcher m = word.matcher(text);
			int found = 0;
			while (m.find()) {
				if (m.group(1).equals("expected_utilities") || tools.has(m.group(1))) {
					found++;
				} else {
					assertTrue(name + " names '" + m.group(1) + "', which is not a tool", false);
				}
			}
			assertTrue(name + " names at least 3 tools", found >= 3);
		}
	}
}
