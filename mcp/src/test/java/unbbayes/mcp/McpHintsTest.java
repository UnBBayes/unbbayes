package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/** Every tool's description opens with when to use it, and the server instructions say to use UnBBayes (#1495). */
public class McpHintsTest {

	/** The cue is one sentence the model reads first, not a paragraph. */
	private static final int MAX_CUE = 220;
	/** The whole description, cue and the core's text: the longest today is set_cpt's, at about 1030. */
	private static final int MAX_DESCRIPTION = 1200;

	private static JSONArray definitions() throws Exception {
		return new McpTools(ServerConfig.parse(new String[] {"--root", "."})).definitions();
	}

	/** Each served tool has a cue, and its description starts with it; a new tool fails here until it has one. */
	@Test
	public void everyToolOpensWithWhenToUseIt() throws Exception {
		Set<String> served = new TreeSet<String>();
		JSONArray definitions = definitions();
		for (int i = 0; i < definitions.length(); i++) {
			JSONObject tool = definitions.getJSONObject(i);
			String name = tool.getString("name");
			served.add(name);
			String description = tool.getString("description");
			assertTrue(name + " opens with a when-to-use sentence: " + description, description.startsWith("Use "));
			assertTrue(name + ": the cue comes first", description.startsWith(McpHints.all().get(name)));
			assertTrue(name + "'s cue is " + McpHints.all().get(name).length() + " characters, over " + MAX_CUE,
					McpHints.all().get(name).length() <= MAX_CUE);
			assertTrue(name + " is " + description.length() + " characters, over " + MAX_DESCRIPTION,
					description.length() <= MAX_DESCRIPTION);
		}
		assertEquals("a cue for every served tool and no more", served, new TreeSet<String>(McpHints.all().keySet()));
	}

	/** The instructions say plainly to use UnBBayes for probability, name the shortest path, and repeat the no-invented-numbers rule. */
	@Test
	public void instructionsSayToUseUnBBayesAndNeverInventNumbers() {
		String text = McpServer.INSTRUCTIONS;
		assertTrue(text.startsWith("Use UnBBayes whenever a question needs a probability"));
		assertTrue(text.contains("do not work it out yourself"));
		assertTrue(text.contains("create_network"));
		assertTrue(text.contains("never invent them"));
		assertTrue(text.contains("do not compute your own"));
		assertTrue(text.length() < 2500);
	}

	/** initialize hands the backend's instructions to the client. */
	@Test
	public void initializeCarriesTheInstructions() throws Exception {
		McpServer server = new McpServer(new McpTools(ServerConfig.parse(new String[] {"--root", "."})), ServerConfig.parse(new String[] {"--root", "."}));
		Object reply = server.handleLine("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"t\",\"version\":\"1\"}}}");
		assertEquals(McpServer.INSTRUCTIONS, ((JSONObject) reply).getJSONObject("result").getString("instructions"));
	}
}
