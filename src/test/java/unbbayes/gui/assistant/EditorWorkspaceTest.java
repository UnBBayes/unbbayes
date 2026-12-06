package unbbayes.gui.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests the assistant's tools on a real editor window (issue #489): reads use a copy and leave
 * the window alone; applied edits are one step in the canvas's undo history.
 */
public class EditorWorkspaceTest {

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private EditorWorkspace workspace;

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/ChestClinic2.net").toURI()));
		SwingUtilities.invokeAndWait(() -> window = new NetworkWindow(net));
		workspace = new EditorWorkspace(window, ActionRegistry.standard());
	}

	private static JSONObject json(String s) {
		return new JSONObject(s.replace('\'', '"'));
	}

	@Test
	public void supportsBayesianNetworks() {
		assertTrue(EditorWorkspace.supports(window));
		assertFalse(EditorWorkspace.supports(null));
		assertTrue(workspace.isEditable());
	}

	@Test
	public void theCopyHasTheSameNodesAndTables() throws Exception {
		ProbabilisticNetwork copy = EditorWorkspace.copy(net);
		assertEquals(net.getNodeCount(), copy.getNodeCount());
		ProbabilisticNode original = (ProbabilisticNode) net.getNodes().get(0);
		ProbabilisticNode copied = (ProbabilisticNode) copy.getNode(original.getName());
		assertEquals(original.getProbabilityFunction().tableSize(), copied.getProbabilityFunction().tableSize());
		for (int i = 0; i < original.getProbabilityFunction().tableSize(); i++) {
			assertEquals(original.getProbabilityFunction().getValue(i), copied.getProbabilityFunction().getValue(i),
					1e-6);
		}
	}

	@Test
	public void readsDoNotTouchTheWindow() {
		String target = net.getNodes().get(0).getName();
		ActionResult result = workspace.read("query", json("{'targets': ['" + target + "']}"));
		assertTrue(result.toString(), result.isOk());
		assertFalse("the window is still in edit mode", window.isCompiled());
		assertFalse(window.getGraphPane().getUndoManager().canUndo());
	}

	@Test
	public void appliedEditsAreOneUndoStepOnTheCanvas() throws Exception {
		String parent = net.getNodes().get(0).getName();
		int before = net.getNodeCount();
		JSONArray calls = new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': '" + parent + "', 'to': 'Fever'}}"));
		ActionResult result = workspace.apply(calls, null);
		assertTrue(result.toString(), result.isOk());
		assertEquals(before + 1, net.getNodeCount());
		SwingUtilities.invokeAndWait(() -> {
			assertNotNull("the canvas shows the new node", window.getGraphPane().getNodeUShape(net.getNode("Fever")));
			assertTrue(window.getGraphPane().getUndoManager().canUndo());
			window.getGraphPane().getUndoManager().undo();
		});
		assertNull(net.getNode("Fever"));
		assertEquals(before, net.getNodeCount());
	}

	@Test
	public void aFailingApplyChangesNothing() {
		int before = net.getNodeCount();
		ActionResult result = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': 'Nope', 'to': 'Fever'}}")), null);
		assertFalse(result.isOk());
		assertEquals(before, net.getNodeCount());
		assertFalse(window.getGraphPane().getUndoManager().canUndo());
	}

	/** Live edits (#702): the changed nodes are selected, and the card's undo works on the canvas history. */
	@Test
	public void changedNodesAreSelectedAndTheStepUndoes() throws Exception {
		String parent = net.getNodes().get(0).getName();
		ActionResult result = workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}"))
				.put(json("{'action': 'add_edge', 'args': {'from': '" + parent + "', 'to': 'Fever'}}")),
				"Assistant change");
		assertTrue(result.toString(), result.isOk());
		assertEquals(new java.util.LinkedHashSet<String>(java.util.Arrays.asList("Fever", parent)),
				EditorWorkspace.touchedNodes(result));
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(unbbayes.draw.UShape.STATE_SELECTED,
					window.getGraphPane().getNodeUShape(net.getNode("Fever")).getState());
			assertEquals(unbbayes.draw.UShape.STATE_SELECTED,
					window.getGraphPane().getNodeUShape(net.getNode(parent)).getState());
		});
		javax.swing.undo.UndoableEdit step = workspace.lastApplied();
		assertNotNull(step);
		assertTrue(workspace.undo(step));
		assertNull(net.getNode("Fever"));
		assertTrue(workspace.redo(step));
		assertNotNull(net.getNode("Fever"));
	}

	/** The user's own edit came after: the card's undo refuses and leaves both. */
	@Test
	public void theStepDoesNotUndoTheUsersLaterEdit() throws Exception {
		workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Fever', 'states': ['yes', 'no']}}")), null);
		javax.swing.undo.UndoableEdit step = workspace.lastApplied();
		workspace.apply(new JSONArray()
				.put(json("{'action': 'add_node', 'args': {'name': 'Cough', 'states': ['yes', 'no']}}")), null);
		assertFalse(workspace.undo(step));
		assertNotNull(net.getNode("Fever"));
		assertNotNull(net.getNode("Cough"));
	}
}
