package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Step 10 of the MCP tutorial, "A tidy drawing" (#2935), in English and in Portuguese. As in
 * {@link McpTutorialBoundsStepTest}, the page is the source of truth: the test runs the {@code [tool]} lines of the
 * step's code block through the action registry, the same actions the MCP server serves, and checks what the step
 * says: the summary it quotes, the three layers, and that {@code undo} puts every node back.
 */
public class McpTutorialLayoutStepTest {

	/** A tool line of a transcript: {@code [tool] name {json}}. */
	private static final Pattern TOOL = Pattern.compile("^\\[tool\\] (\\w+) (\\{.*\\})$");

	/** The lines of step 10, up to the next {@code ## } heading. */
	private static List<String> step(String path) throws Exception {
		List<String> ret = new ArrayList<String>();
		boolean in = false;
		for (String line : TutorialPage.read(path).lines()) {
			if (line.startsWith("## ")) {
				in = line.startsWith("## 10. ");
			}
			if (in) {
				ret.add(line);
			}
		}
		assertTrue(path + " has a step 10", !ret.isEmpty());
		return ret;
	}

	/** Node name to its position, "x,y", as {@code describe_network} gives it. */
	private static Map<String, double[]> positions(ActionRegistry actions, NetworkSession session) {
		ActionResult result = actions.run(session, "describe_network", new JSONObject());
		assertTrue(result.toString(), result.isOk());
		JSONArray nodes = result.getData().getJSONArray("nodes");
		Map<String, double[]> ret = new LinkedHashMap<String, double[]>();
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject node = nodes.getJSONObject(i);
			ret.put(node.getString("name"), new double[] { node.getDouble("x"), node.getDouble("y") });
		}
		return ret;
	}

	private static void checkPage(String path) throws Exception {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		Map<String, double[]> before = null;
		ActionResult last = null;
		int calls = 0;
		List<String> step = step(path);
		for (String line : step) {
			Matcher tool = TOOL.matcher(line.trim());
			if (!tool.matches()) {
				continue;
			}
			calls++;
			if ("layout_network".equals(tool.group(1))) {
				before = positions(actions, session);
			}
			last = actions.run(session, tool.group(1), new JSONObject(tool.group(2)));
			assertTrue(line + " failed: " + last, last.isOk());
		}
		assertEquals("the step's tool calls", 11, calls);
		assertEquals("layout_network", last.getAction());

		// the summary the step quotes, word for word
		String quoted = "\"" + last.getSummary() + "\"";
		boolean found = false;
		for (String line : step) {
			found |= line.contains(quoted);
		}
		assertTrue(path + " quotes the summary " + quoted, found);

		// built node by node, an effect is not below its cause; after the call, there are three layers
		assertTrue("MaryCalls starts no lower than Alarm", before.get("MaryCalls")[1] <= before.get("Alarm")[1]);
		Map<String, double[]> after = positions(actions, session);
		assertEquals(after.get("Burglary")[1], after.get("Earthquake")[1], 0);
		assertTrue("Alarm is below its causes", after.get("Alarm")[1] > after.get("Burglary")[1]);
		assertTrue("JohnCalls is below Alarm", after.get("JohnCalls")[1] > after.get("Alarm")[1]);
		assertEquals(after.get("JohnCalls")[1], after.get("MaryCalls")[1], 0);

		// "undo puts every node back"
		assertTrue(actions.run(session, "undo", new JSONObject()).isOk());
		Map<String, double[]> undone = positions(actions, session);
		for (Map.Entry<String, double[]> node : before.entrySet()) {
			assertEquals(node.getKey(), node.getValue()[0], undone.get(node.getKey())[0], 0);
			assertEquals(node.getKey(), node.getValue()[1], undone.get(node.getKey())[1], 0);
		}
	}

	/** The English step does what it says. */
	@Test
	public void englishStepMatchesTheServer() throws Exception {
		checkPage("docs/tutorials/mcp.md");
	}

	/** The Portuguese step does what it says. */
	@Test
	public void portugueseStepMatchesTheServer() throws Exception {
		checkPage("docs/pt/tutorial-mcp.md");
	}
}
