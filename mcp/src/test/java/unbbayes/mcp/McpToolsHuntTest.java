package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Ignore;
import org.junit.Test;

/**
 * Hunt of 2026-12-09 for the MCP tools' session handling. One confirmed bug (#1202, ignored until fixed);
 * the other tests are controls that pass and keep the behaviour they show.
 */
public class McpToolsHuntTest {

	private static JSONObject open(McpTools t) {
		return t.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
	}

	/** Expected: reading a network touches only the one named; the least recently used is evicted. */
	@Test
	public void evictsLeastRecentlyUsed() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()).withMaxNetworks(2));
		open(t); // n1
		open(t); // n2
		t.call("describe_network", new JSONObject().put("network", "n1")); // n1 now newest
		open(t); // n3 -> n2 must go
		assertEquals("[n1, n3]", t.openIds().toString());
	}

	/** Expected: {"network": null} means "not given": the last network used. Actual: unknown network "null". */
	@Ignore("#1202")
	@Test
	public void nullNetworkArgumentMeansLastUsed() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		open(t);
		JSONObject r = t.call("describe_network", new JSONObject("{\"network\":null}"));
		assertTrue(r.toString(), r.getBoolean("ok"));
	}

	/** Expected: a failed open (bad path) does not consume an id nor change the current network. */
	@Test
	public void failedOpenKeepsCurrent() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		open(t);
		t.call("open_network", new JSONObject().put("path", Fixtures.path("nope.net")));
		JSONObject r = open(t);
		assertEquals("n2", r.getString("network"));
		assertEquals("[n1, n2]", t.openIds().toString());
	}

	/** Expected: read-only mode offers no tool that edits, and batch/undo/redo/save are absent. */
	@Test
	public void readOnlyOffersNoEditingTools() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()).withReadOnly(true));
		for (String n : new String[] { "batch", "undo", "redo", "save_network", "add_node", "set_cpt", "create_network",
				"set_node_color", "set_cpt_noisy_or", "set_explanation", "move_node", "set_hierarchy" }) {
			assertTrue(n + " offered in read-only", !t.has(n));
		}
	}

	/** Control (passes): a path that leaves the --root folder, through "..", is refused. */
	@Test
	public void rootEscapeByDotDot() {
		McpTools t = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		JSONObject r = t.call("open_network", new JSONObject().put("path", Fixtures.root() + "/../../../pom.xml"));
		assertTrue(r.toString(), !r.getBoolean("ok"));
		JSONObject s = t.call("open_network", new JSONObject().put("path", Fixtures.root() + "/../alarm.xml"));
		assertTrue(s.toString(), !s.getBoolean("ok"));
	}

}
