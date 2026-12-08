package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import javax.swing.undo.UndoManager;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tests of the registry (issue #486): tool definitions, errors that never throw, batches, a
 * shared undo manager and the refresh hook.
 */
public class ActionRegistryTest extends ActionTestSupport {

	/** Every action has a unique snake_case name, a description and an object schema. */
	@Test
	public void toolDefinitions() {
		JSONArray tools = actions.toolDefinitions();
		Set<String> names = new HashSet<String>();
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			String name = tool.getString("name");
			assertTrue(name, name.matches("[a-z_]+"));
			assertTrue(name, names.add(name));
			assertTrue(name, tool.getString("description").length() > 40);
			JSONObject schema = tool.getJSONObject("inputSchema");
			assertEquals("object", schema.getString("type"));
			assertFalse(schema.getBoolean("additionalProperties"));
		}
		for (String expected : new String[] { "new_network", "create_network", "open_network", "save_network", "describe_network",
				"add_node", "remove_node", "rename_node", "set_states", "add_edge", "remove_edge", "move_node", "get_cpt", "set_cpt",
				"compile", "set_evidence", "clear_evidence", "query", "d_separated", "expected_utilities", "check_network", "undo", "redo", "batch" }) {
			assertTrue(expected, names.contains(expected));
		}
		assertTrue(actions.get("query").isReadOnly());
		assertFalse(actions.get("add_node").isReadOnly());
	}

	/** An unknown action and a wrong argument type come back as failed results. */
	@Test
	public void errorsAreResults() {
		ActionResult unknown = actions.run(session, "fly", null);
		assertEquals(ActionException.UNKNOWN_ACTION, unknown.getError().getCode());
		JSONObject wire = unknown.toJSON();
		assertFalse(wire.getBoolean("ok"));
		assertTrue(wire.getJSONObject("error").getString("hint").contains("add_node"));
		ok("new_network", "{'name': 'N'}");
		fails(ActionException.INVALID_ARGUMENTS, "add_node", "{'name': 5, 'states': ['a', 'b']}");
		ActionResult done = actions.run(session, "add_node", json("{'name': 'A', 'states': ['a', 'b']}"));
		assertTrue(done.toJSON().getBoolean("undoable"));
		assertTrue(done.getSummary().contains("Added node A"));
	}

	/** A batch builds a network as one undo step. */
	@Test
	public void batchIsOneStep() {
		ok("new_network", "{'name': 'N'}");
		JSONObject result = ok("batch", "{'name': 'Build', 'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'Rain', 'states': ['yes', 'no']}},"
				+ "{'action': 'add_node', 'args': {'name': 'Wet', 'states': ['yes', 'no']}},"
				+ "{'action': 'add_edge', 'args': {'from': 'Rain', 'to': 'Wet'}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'Rain', 'probabilities': [0.2, 0.8]}},"
				+ "{'action': 'set_cpt', 'args': {'node': 'Wet', 'probabilities': [[0.9, 0.1], [0.1, 0.9]]}},"
				+ "{'action': 'set_evidence', 'args': {'evidence': {'Wet': 'yes'}}},"
				+ "{'action': 'query', 'args': {'targets': ['Rain']}}]}");
		assertEquals(7, result.getJSONArray("results").length());
		assertEquals("Build", session.getUndoManager().getPresentationName());
		assertEquals(0.18 / (0.18 + 0.08),
				posterior(result.getJSONArray("results").getJSONObject(6).getJSONObject("data"), "Rain")[0], 1e-5);
		ok("undo", null);
		assertEquals(0, session.getNetwork().getNodeCount());
		ok("redo", null);
		assertEquals(2, session.getNetwork().getNodeCount());
	}

	/** A failing batch takes back the earlier calls and keeps the evidence as it was. */
	@Test
	public void failedBatchChangesNothing() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		String undoBefore = session.getUndoName();
		ActionException e = fails(ActionException.WOULD_CREATE_CYCLE, "batch", "{'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'Age', 'states': ['young', 'old']}},"
				+ "{'action': 'clear_evidence'},"
				+ "{'action': 'add_edge', 'args': {'from': 'Test', 'to': 'Disease'}}]}");
		assertTrue(e.getMessage(), e.getMessage().startsWith("actions[2] (add_edge) failed"));
		assertNull(session.getNetwork().getNode("Age"));
		assertEquals("positive", session.getEvidence().get("Test").getState());
		assertEquals(undoBefore, session.getUndoName());
		fails(ActionException.INVALID_ARGUMENTS, "batch", "{'actions': [{'action': 'new_network', 'args': {'name': 'X'}}]}");
		fails(ActionException.INVALID_ARGUMENTS, "batch", "{'actions': [{'action': 'batch'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "batch", "{'actions': []}");
	}

	/** In the editor, actions record in the editor's undo manager and run its refresh. */
	@Test
	public void sharedUndoManagerAndRefresh() {
		final int[] refreshes = { 0 };
		UndoManager editorUndo = new UndoManager();
		NetworkSession editor = new NetworkSession(new ProbabilisticNetwork("Open"), editorUndo, new Runnable() {
			public void run() {
				refreshes[0]++;
			}
		});
		ActionResult r = actions.run(editor, "add_node", json("{'name': 'A', 'states': ['a', 'b']}"));
		assertTrue(r.toString(), r.isOk());
		assertTrue(editorUndo.canUndo());
		assertTrue(refreshes[0] > 0);
		int before = refreshes[0];
		editorUndo.undo(); // Edit > Undo in the editor
		assertTrue("undo from the editor refreshes too", refreshes[0] > before);
		assertNull(editor.getNetwork().getNode("A"));
		// a query notices the editor's change: no stale tree
		ActionResult again = actions.run(editor, "add_node", json("{'name': 'B', 'states': ['a', 'b']}"));
		assertTrue(again.isOk());
		assertNotNull(actions.run(editor, "query", null).getData());
	}

	/** Edits made directly to the network (as the editor does) make the compiled tree stale. */
	@Test
	public void outsideEditsRecompile() throws Exception {
		buildDiseaseTest();
		ok("query", null);
		assertTrue(session.isCompiled());
		new CptLayout(session.node("Disease")).set(0, 0, 0.02f);
		new CptLayout(session.node("Disease")).set(0, 1, 0.98f);
		assertFalse(session.isCompiled());
		assertEquals(0.02, posterior(ok("query", null), "Disease")[0], 1e-6);
	}

	/** The Portuguese undo names exist for every key. */
	@Test
	public void portugueseUndoNames() {
		java.util.ResourceBundle en = java.util.ResourceBundle.getBundle(
				unbbayes.actions.resources.ActionResources.class.getName(), java.util.Locale.ENGLISH);
		java.util.ResourceBundle pt = java.util.ResourceBundle.getBundle(
				unbbayes.actions.resources.ActionResources.class.getName(), new java.util.Locale("pt"));
		for (String key : en.keySet()) {
			assertNotNull(key, pt.getString(key));
		}
		assertEquals("Adicionar Nó", pt.getString("addNodeEdit"));
	}

	/**
	 * A registry without some actions has no way to reach them, not even inside a batch
	 * (#749): the web service's fence for file and undo actions.
	 */
	@Test
	public void standardWithoutLeavesActionsOutOfBatchesToo() {
		Set<String> removed = new HashSet<String>();
		removed.add("open_network");
		removed.add("save_network");
		removed.add("undo");
		removed.add("not_an_action");
		ActionRegistry fenced = ActionRegistry.standardWithout(removed);
		assertNull(fenced.get("open_network"));
		assertNull(fenced.get("undo"));
		assertNotNull(fenced.get("redo"));
		assertNotNull(fenced.get("batch"));
		assertEquals(actions.getActions().size() - 3, fenced.getActions().size());

		assertEquals(ActionException.UNKNOWN_ACTION, fenced.run(session, "undo", null).getError().getCode());
		assertTrue(fenced.run(session, "new_network", json("{'name': 'N'}")).isOk());
		ActionResult sneaked = fenced.run(session, "batch", json("{'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'A', 'states': ['a', 'b']}},"
				+ "{'action': 'save_network', 'args': {'path': 'x.net'}}]}"));
		assertEquals(ActionException.INVALID_ARGUMENTS, sneaked.getError().getCode());
		assertFalse(sneaked.getError().getHint(), sneaked.getError().getHint().contains("save_network"));
		assertEquals(0, session.getNetwork().getNodeCount());

		ActionResult allowed = fenced.run(session, "batch", json("{'actions': ["
				+ "{'action': 'add_node', 'args': {'name': 'A', 'states': ['a', 'b']}}]}"));
		assertTrue(allowed.toJSON().toString(), allowed.isOk());
		assertEquals(1, session.getNetwork().getNodeCount());
		// the standard registry is untouched
		assertNotNull(actions.get("open_network"));
	}

	/**
	 * With exact node names on, a node is found by its name only, never by its label (#749):
	 * the web service replays logged calls and must find the same nodes under newer code.
	 */
	@Test
	public void exactNodeNamesFindNodesByNameOnly() {
		assertFalse(session.isExactNodeNames());
		session.setExactNodeNames(true);
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'L', 'states': ['yes', 'no'], 'description': 'Has lung cancer'}");
		ok("query", "{'targets': ['L']}");
		fails(ActionException.UNKNOWN_NODE, "query", "{'targets': ['Has lung cancer']}");
		fails(ActionException.UNKNOWN_NODE, "query", "{'targets': ['l']}");
	}
}
