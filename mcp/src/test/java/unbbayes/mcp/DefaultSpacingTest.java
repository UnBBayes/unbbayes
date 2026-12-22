package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Nodes the server places by default leave room for a belief card (#1843): the core from Central spaces them
 * 160 px apart, a compiled card is 250 px wide, so a second test's card was drawn over the first's in the
 * window and in a screenshot. These run through {@link McpTools}, the way a client's calls do.
 */
public class DefaultSpacingTest {

	private McpTools tools() throws Exception {
		return new McpTools(ServerConfig.parse(new String[] {"--root", Files.createTempDirectory("unbbayes-nets").toRealPath().toString()}));
	}

	/** No two of the network's belief cards overlap; the card is as wide as the server says and as high as its states. */
	private void assertNoOverlap(McpTools tools, String label) {
		JSONArray nodes = tools.call("describe_network", new JSONObject()).getJSONObject("data").getJSONArray("nodes");
		List<JSONObject> list = new ArrayList<JSONObject>();
		for (int i = 0; i < nodes.length(); i++) {
			list.add(nodes.getJSONObject(i));
		}
		for (int i = 0; i < list.size(); i++) {
			for (int j = i + 1; j < list.size(); j++) {
				JSONObject a = list.get(i);
				JSONObject b = list.get(j);
				boolean apart = a.getDouble("x") + 250 <= b.getDouble("x") || b.getDouble("x") + 250 <= a.getDouble("x")
						|| a.getDouble("y") + 54 + 20 * a.getJSONArray("states").length() <= b.getDouble("y")
						|| b.getDouble("y") + 54 + 20 * b.getJSONArray("states").length() <= a.getDouble("y");
				assertTrue(label + ": " + a.getString("name") + " and " + b.getString("name") + " overlap", apart);
			}
		}
	}

	private JSONObject node(String name, String... parents) {
		JSONObject ret = new JSONObject().put("name", name).put("states", new JSONArray().put("yes").put("no"));
		if (parents.length > 0) {
			ret.put("parents", new JSONArray(parents));
		}
		return ret;
	}

	/** add_node without a position: seven nodes, two rows of the grid, none over another, and the result says where. */
	@Test
	public void addNodeDefaultsDoNotOverlap() throws Exception {
		McpTools tools = tools();
		tools.call("new_network", new JSONObject().put("name", "Spacing"));
		for (int i = 0; i < 7; i++) {
			JSONObject added = tools.call("add_node", new JSONObject().put("name", "N" + i).put("states", new JSONArray().put("a").put("b")));
			assertTrue(added.toString(), added.getBoolean("ok"));
			assertEquals("the result gives the position used", 100 + 300 * (i % 5), added.getJSONObject("data").getDouble("x"), 0.5);
		}
		assertNoOverlap(tools, "add_node");
	}

	/** A position the caller gives stays as it is, and the next default cell skips it. */
	@Test
	public void aGivenPositionIsKept() throws Exception {
		McpTools tools = tools();
		tools.call("new_network", new JSONObject().put("name", "Spacing"));
		JSONObject at = tools.call("add_node", new JSONObject().put("name", "A").put("states", new JSONArray().put("a").put("b"))
				.put("x", 100).put("y", 80));
		assertEquals(100, at.getJSONObject("data").getDouble("x"), 0.5);
		JSONObject next = tools.call("add_node", new JSONObject().put("name", "B").put("states", new JSONArray().put("a").put("b")));
		assertEquals("the first cell is taken", 400, next.getJSONObject("data").getDouble("x"), 0.5);
	}

	/** create_network: a cause with three effects, side by side one level down. */
	@Test
	public void createNetworkSiblingsDoNotOverlap() throws Exception {
		McpTools tools = tools();
		JSONObject made = tools.call("create_network", new JSONObject().put("name", "Spacing").put("nodes", new JSONArray()
				.put(node("Cause")).put(node("E1", "Cause")).put(node("E2", "Cause")).put(node("E3", "Cause"))));
		assertTrue(made.toString(), made.getBoolean("ok"));
		assertNoOverlap(tools, "create_network");
	}

	/** bayes_update builds its network with create_network: the hypothesis and three tests. */
	@Test
	public void bayesUpdateNetworkDoesNotOverlap() throws Exception {
		McpTools tools = tools();
		JSONObject updated = tools.call("bayes_update", new JSONObject().put("hypothesis", "Disease").put("prior", 0.01)
				.put("results", new JSONArray()
						.put(new JSONObject().put("name", "T1").put("sensitivity", 0.9).put("false_positive_rate", 0.1).put("result", "positive"))
						.put(new JSONObject().put("name", "T2").put("sensitivity", 0.8).put("false_positive_rate", 0.05).put("result", "positive"))
						.put(new JSONObject().put("name", "T3").put("sensitivity", 0.7).put("false_positive_rate", 0.2).put("result", "negative"))));
		assertTrue(updated.toString(), updated.getBoolean("ok"));
		assertNoOverlap(tools, "bayes_update");
	}

	/** batch: add_node steps without a position take the cells in order, none over another. */
	@Test
	public void batchAddNodesDoNotOverlap() throws Exception {
		McpTools tools = tools();
		tools.call("new_network", new JSONObject().put("name", "Spacing"));
		JSONArray calls = new JSONArray();
		for (int i = 0; i < 6; i++) {
			calls.put(new JSONObject().put("action", "add_node").put("args",
					new JSONObject().put("name", "N" + i).put("states", new JSONArray().put("a").put("b"))));
		}
		JSONObject ran = tools.call("batch", new JSONObject().put("actions", calls));
		assertTrue(ran.toString(), ran.getBoolean("ok"));
		assertNoOverlap(tools, "batch");
	}

	/** The grid is a card plus a gap across, and a card of eight states plus a gap down. */
	@Test
	public void theGridIsWideEnoughForACard() {
		assertEquals(300, DefaultSpacing.GRID_X);
		assertEquals(254, DefaultSpacing.GRID_Y);
	}
}
