package unbbayes.gui.undo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;

import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;

import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshotTest;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Tests for {@link NodeEdit}, undo of edits to one node's name, description, states and
 * table (issue #12, ADR-002 slice 5). Plain model code, no window.
 */
public class NodeEditTest {

	private ProbabilisticNetwork net;
	private Node smoker; // parent of LungCancer and Bronchitis

	@Before
	public void setUp() throws Exception {
		net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		smoker = net.getNode("Smoker");
		assertNotNull(smoker);
		assertFalse(smoker.getChildren().isEmpty());
	}

	private String signature() {
		return NodeGroupSnapshotTest.signature(net);
	}

	private static PotentialTable tableOf(Node node) {
		return ((ProbabilisticNode) node).getProbabilityFunction();
	}

	/** Sets every value of the node's and its children's tables to something distinct. */
	private static void fillTables(Node node) {
		float v = 0.01f;
		for (Node owner : withChildren(node)) {
			PotentialTable table = tableOf(owner);
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, v);
				v += 0.01f;
			}
		}
	}

	private static java.util.List<Node> withChildren(Node node) {
		java.util.List<Node> nodes = new java.util.ArrayList<Node>();
		nodes.add(node);
		nodes.addAll(node.getChildren());
		return nodes;
	}

	/** Nothing changed: no edit, so Enter without typing records nothing. */
	@Test
	public void noChangeGivesNoEdit() {
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setName(smoker.getName());
		assertNull(NodeEdit.between(before, "Rename", null, null));
	}

	/** Rename, undo, redo; the network finds the node by its name each time. */
	@Test
	public void undoRedoRename() {
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setName("Smokes");
		final int[] refreshed = { 0 };
		NodeEdit edit = NodeEdit.between(before, "Rename", null, new Runnable() {
			public void run() {
				refreshed[0]++;
			}
		});
		assertNotNull(edit);
		assertEquals("Rename", edit.getPresentationName());
		edit.undo();
		assertEquals("Smoker", smoker.getName());
		assertSame(smoker, net.getNode("Smoker"));
		assertNull(net.getNode("Smokes"));
		edit.redo();
		assertSame(smoker, net.getNode("Smokes"));
		assertEquals(2, refreshed[0]);
	}

	/** Undo of a rename fails (and says so) if another node took the old name meanwhile. */
	@Test
	public void undoRenameFailsIfNameTaken() {
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setName("Smokes");
		NodeEdit edit = NodeEdit.between(before, "Rename", null, null);
		net.getNode("Asia").setName("Smoker"); // not recorded
		try {
			edit.undo();
			fail("expected CannotUndoException");
		} catch (CannotUndoException expected) {
			assertEquals("Smokes", smoker.getName());
		}
	}

	@Test
	public void undoRedoDescription() {
		String old = smoker.getDescription();
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setDescription("Does the patient smoke?");
		NodeEdit edit = NodeEdit.between(before, "Edit Description", null, null);
		edit.undo();
		assertEquals(old, smoker.getDescription());
		edit.redo();
		assertEquals("Does the patient smoke?", smoker.getDescription());
	}

	/**
	 * Remove a state: the node's table and its children's lose values. Undo gives back the
	 * state and exactly the values there were; redo removes it again, as the button did.
	 */
	@Test
	public void undoRemoveStateRestoresTablesExactly() {
		smoker.appendState("sometimes"); // one more state, so removing one leaves at least two
		fillTables(smoker);
		String before = signature();
		NodeEdit.State state = NodeEdit.capture(net, smoker);
		smoker.removeLastState();
		String after = signature();
		NodeEdit edit = NodeEdit.between(state, "Remove State", null, null);
		assertNotNull(edit);

		edit.undo();
		assertEquals(before, signature());
		edit.redo();
		assertEquals(after, signature());
		edit.undo();
		assertEquals(before, signature());
	}

	/** Add a state, fill in its new cells, undo: back to the old tables; redo: the new ones. */
	@Test
	public void undoRedoAddStateWithEditedCells() {
		fillTables(smoker);
		int states = smoker.getStatesSize();
		String before = signature();
		NodeEdit.State state = NodeEdit.capture(net, smoker);
		smoker.appendState("sometimes");
		tableOf(smoker).setValue(tableOf(smoker).tableSize() - 1, 0.42f);
		String after = signature();
		NodeEdit edit = NodeEdit.between(state, "Add State", null, null);

		edit.undo();
		assertEquals(before, signature());
		assertEquals(states, smoker.getStatesSize());
		edit.redo();
		assertEquals(after, signature());
		assertEquals(0.42f, tableOf(smoker).getValue(tableOf(smoker).tableSize() - 1), 0f);
	}

	@Test
	public void undoRenameState() {
		String old = smoker.getStateAt(0);
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		smoker.setStateAt("heavy", 0);
		NodeEdit edit = NodeEdit.between(before, "Rename State", null, null);
		edit.undo();
		assertEquals(old, smoker.getStateAt(0));
		edit.redo();
		assertEquals("heavy", smoker.getStateAt(0));
	}

	/**
	 * Cell edits with the same burst key become one step in an {@link UndoManager}; an edit
	 * with another key, or after an undo, is a step of its own.
	 */
	@Test
	public void cellEditsWithSameBurstKeyCoalesce() {
		UndoManager manager = new UndoManager();
		Object burst = new Object();
		PotentialTable table = tableOf(smoker);
		float v0 = table.getValue(0), v1 = table.getValue(1);
		String original = signature();

		NodeEdit.State before = NodeEdit.capture(net, smoker);
		table.setValue(0, 0.3f);
		manager.addEdit(NodeEdit.between(before, "Edit Table", burst, null));
		before = NodeEdit.capture(net, smoker);
		table.setValue(1, 0.7f);
		manager.addEdit(NodeEdit.between(before, "Edit Table", burst, null));
		String edited = signature();

		manager.undo();
		assertFalse("two cells, one step", manager.canUndo());
		assertEquals(original, signature());
		assertEquals(v0, table.getValue(0), 0f);
		assertEquals(v1, table.getValue(1), 0f);
		manager.redo();
		assertEquals(edited, signature());

		// after an undo/redo, the same key starts a new step
		before = NodeEdit.capture(net, smoker);
		table.setValue(0, 0.9f);
		manager.addEdit(NodeEdit.between(before, "Edit Table", burst, null));
		manager.undo();
		assertEquals(edited, signature());
		assertTrue(manager.canUndo());
	}

	/** A different burst key (the table was shown again) or none: separate steps. */
	@Test
	public void differentBurstKeysDoNotCoalesce() {
		UndoManager manager = new UndoManager();
		PotentialTable table = tableOf(smoker);
		NodeEdit.State before = NodeEdit.capture(net, smoker);
		table.setValue(0, 0.3f);
		manager.addEdit(NodeEdit.between(before, "Edit Table", new Object(), null));
		String afterFirst = signature();
		before = NodeEdit.capture(net, smoker);
		table.setValue(1, 0.7f);
		manager.addEdit(NodeEdit.between(before, "Edit Table", new Object(), null));
		manager.undo();
		assertEquals(afterFirst, signature());
		assertTrue(manager.canUndo());
	}

	/**
	 * A node that will not drop a state (a utility node ignores removeLastState) makes undo
	 * fail with CannotUndoException instead of looping forever.
	 */
	@Test(timeout = 5000)
	public void nodeThatRefusesToDropAStateFailsInsteadOfLooping() {
		UtilityNode utility = new UtilityNode();
		utility.setName("U");
		net.addNode(utility);
		utility.removeStates();
		NodeEdit.State before = NodeEdit.capture(net, utility); // no states
		utility.appendState("u");
		NodeEdit edit = NodeEdit.between(before, "Add State", null, null);
		assertNotNull(edit);
		try {
			edit.undo();
			fail("expected CannotUndoException");
		} catch (CannotUndoException expected) {
			assertEquals(1, utility.getStatesSize());
		}
	}
}
