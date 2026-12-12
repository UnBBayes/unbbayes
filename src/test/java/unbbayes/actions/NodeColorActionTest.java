package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tests of set_node_color and the colour in describe_network (issue #964). */
public class NodeColorActionTest extends ActionTestSupport {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private JSONObject describedNode(String name) {
		JSONObject d = ok("describe_network", null);
		for (int i = 0; i < d.getJSONArray("nodes").length(); i++) {
			JSONObject node = d.getJSONArray("nodes").getJSONObject(i);
			if (node.getString("name").equals(name)) {
				return node;
			}
		}
		throw new AssertionError(name);
	}

	/** A new node has its type's colour, which describe_network leaves out. */
	@Test
	public void defaultColourIsNotListed() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		assertFalse(describedNode("A").has("color"));
	}

	/** set_node_color sets the colour, describe lists it, and undo and redo take it back and forth. */
	@Test
	public void setUndoRedo() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		Color before = session.getNetwork().getNode("A").getColor();
		JSONObject r = ok("set_node_color", "{'name': 'A', 'color': '#1A2b3C'}");
		assertEquals("#1a2b3c", r.getString("color"));
		assertEquals(new Color(0x1a2b3c), session.getNetwork().getNode("A").getColor());
		assertEquals("#1a2b3c", describedNode("A").getString("color"));
		assertEquals("Node Color", ok("describe_network", null).getString("undo"));
		ok("undo", null);
		assertEquals(before, session.getNetwork().getNode("A").getColor());
		assertFalse(describedNode("A").has("color"));
		ok("redo", null);
		assertEquals("#1a2b3c", describedNode("A").getString("color"));
	}

	/**
	 * Resetting a node that was never coloured changes nothing and records no undo step. A new
	 * node already holds its type's colour (the node constructors set it, and the desktop draws
	 * it as is), so reset writes that same colour rather than null.
	 */
	@Test
	public void resetOfANeverColouredNodeRecordsNoEdit() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		Color fresh = session.getNetwork().getNode("A").getColor();
		assertTrue("a new node holds its type's colour", fresh != null);
		String undoBefore = ok("describe_network", null).optString("undo", null);
		ActionResult result = actions.run(session, "set_node_color", json("{'name': 'A'}"));
		assertTrue(result.isOk());
		assertFalse(result.isUndoable());
		assertEquals(fresh, session.getNetwork().getNode("A").getColor());
		assertEquals(undoBefore, ok("describe_network", null).optString("undo", null));
	}

	/** Without a colour, or with null, the node gets its default colour back. */
	@Test
	public void resetToDefault() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("set_node_color", "{'name': 'A', 'color': '#123456'}");
		JSONObject r = ok("set_node_color", "{'name': 'A', 'color': null}");
		assertTrue(r.isNull("color"));
		assertFalse(describedNode("A").has("color"));
		ok("set_node_color", "{'name': 'A', 'color': '#123456'}");
		ok("set_node_color", "{'name': 'A'}");
		assertFalse(describedNode("A").has("color"));
	}

	/** The inverse puts the colour before back, including "default". */
	@Test
	public void inverse() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ActionResult first = actions.run(session, "set_node_color", new JSONObject("{'name': 'A', 'color': '#00ff00'}"));
		assertTrue(first.getInverse().getJSONObject("args").isNull("color"));
		ActionResult second = actions.run(session, "set_node_color", new JSONObject("{'name': 'A', 'color': '#0000ff'}"));
		JSONObject inverse = second.getInverse();
		assertEquals("set_node_color", inverse.getString("action"));
		assertTrue(actions.run(session, "set_node_color", inverse.getJSONObject("args")).isOk());
		assertEquals("#00ff00", describedNode("A").getString("color"));
	}

	/** The same colour again records no step; a bad colour or node fails. */
	@Test
	public void validation() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("set_node_color", "{'name': 'A', 'color': '#abcdef'}");
		ActionResult again = actions.run(session, "set_node_color", new JSONObject("{'name': 'A', 'color': '#ABCDEF'}"));
		assertTrue(again.isOk());
		assertFalse(again.isUndoable());
		fails(ActionException.INVALID_ARGUMENTS, "set_node_color", "{'name': 'A', 'color': 'red'}");
		fails(ActionException.INVALID_ARGUMENTS, "set_node_color", "{'name': 'A', 'color': '#abc'}");
		fails(ActionException.UNKNOWN_NODE, "set_node_color", "{'name': 'Z', 'color': '#abcdef'}");
	}

	/** The colour is saved in .net and comes back when the file opens. */
	@Test
	public void roundTripsThroughNet() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("add_node", "{'name': 'B', 'states': ['y', 'n']}");
		ok("set_node_color", "{'name': 'A', 'color': '#336699'}");
		File file = new File(folder.getRoot(), "coloured.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		ok("new_network", "{'name': 'Other'}");
		ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertEquals("#336699", describedNode("A").getString("color"));
		assertFalse(describedNode("B").has("color"));
	}
}
