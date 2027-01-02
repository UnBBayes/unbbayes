package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.File;

import javax.swing.JTable;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.Node;
import unbbayes.prs.bn.NodeGroupSnapshotTest;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Undo/redo of edits made in the panel above the canvas (issue #12, ADR-002 slice 5): the
 * name and description fields, the + and − state buttons, and the cells of the table.
 * Driven through the same listeners the user's keys and clicks reach. The panel itself
 * after undo/redo is tested in {@link UndoTablePanelTest}.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class UndoNodeEditsTest {

	private ProbabilisticNetwork net;
	private NetworkWindow window;
	private GraphPane pane;

	@Before
	public void setUp() throws Throwable {
		// build the window on the EDT and let its layout finish before the test (#64)
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				net = (ProbabilisticNetwork) new NetIO().load(
						new File(getClass().getResource("/ChestClinic2.net").toURI()));
				window = new NetworkWindow(net);
				pane = window.getGraphPane();
				pane.update();
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void closeWindow() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	private String signature() {
		return NodeGroupSnapshotTest.signature(net);
	}

	private PNEditionPane panel() {
		return window.getNetWindowEdition();
	}

	/** Selects the node on the canvas and shows it in the panel, as a click does. */
	private Node select(String name) {
		Node node = net.getNode(name);
		for (Node other : net.getNodes()) {
			pane.getNodeUShape(other).setState(UShape.STATE_NONE, null);
		}
		pane.getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		pane.onSelectionChanged();
		pane.showCPT(node);
		assertSame(node, window.getTableOwner());
		return node;
	}

	/** Types {@code text} into the field and presses Enter. */
	private static void typeAndEnter(JTextField field, String text) {
		field.setText(text);
		KeyEvent enter = new KeyEvent(field, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_ENTER, '\n');
		for (KeyListener listener : field.getKeyListeners()) {
			listener.keyPressed(enter);
		}
	}

	private JTable shownTable() {
		return panel().getTable().getTable();
	}

	private static void assertUndoName(GraphPane pane, String english, String portuguese) {
		String name = pane.getUndoManager().getUndoPresentationName();
		assertTrue(name, name.endsWith(english) || name.endsWith(portuguese));
	}

	@Test
	public void testUndoRedoRenameFromNameField() {
		Node smoker = select("Smoker");
		typeAndEnter(panel().getTxtName(), "Smokes");
		assertEquals("Smokes", smoker.getName());
		assertUndoName(pane, "Rename", "Renomear");

		pane.undo();
		assertEquals("Smoker", smoker.getName());
		assertSame(smoker, net.getNode("Smoker"));
		assertEquals("the panel shows the name undo put back", "Smoker", panel().getTxtName().getText());
		assertSame("the renamed node is the one shown", smoker, window.getTableOwner());
		pane.redo();
		assertEquals("Smokes", smoker.getName());
		assertEquals("Smokes", panel().getTxtName().getText());
	}

	/** Enter in the name field without changing the name records nothing. */
	@Test
	public void testEnterWithoutChangeRecordsNothing() {
		select("Smoker");
		typeAndEnter(panel().getTxtName(), "Smoker");
		assertFalse(pane.canUndo());
	}

	@Test
	public void testUndoRedoDescription() {
		Node smoker = select("Smoker");
		String old = smoker.getDescription();
		typeAndEnter(panel().getTxtDescription(), "Smokes tobacco");
		assertUndoName(pane, "Edit Description", "Editar Descrição");
		pane.undo();
		assertEquals(old, smoker.getDescription());
		assertEquals(old, panel().getTxtDescription().getText());
		pane.redo();
		assertEquals("Smokes tobacco", smoker.getDescription());
	}

	/** A new description leaves the node in its folder, also in the saved file (#4331). */
	@Test
	public void testDescriptionKeepsFolder() throws Exception {
		NodeHierarchy folders = net.getNodeHierarchy();
		Node smoker = select("Smoker");
		folders.getRoot().add("Habits").add(folders.findEntryOf(smoker));
		String old = smoker.getDescription();

		typeAndEnter(panel().getTxtDescription(), "Smokes tobacco");
		assertEquals("Habits", folderAfterSaving("Smokes tobacco"));
		pane.undo();
		assertEquals("Habits", folderAfterSaving(old));
		pane.redo();
		assertEquals("Habits", folderAfterSaving("Smokes tobacco"));
	}

	/**
	 * With folders, the file could not tell two nodes with one description apart, and Undo after a visit to the hierarchy pane
	 * moved them (#4331). So the field refuses the description of another node, and the name of a folder.
	 */
	@Test
	public void testDescriptionThatFoldersCannotTellApartIsRefused() throws Exception {
		NodeHierarchy folders = net.getNodeHierarchy();
		Node smoker = select("Smoker");
		folders.getRoot().add("Habits").add(folders.findEntryOf(smoker));
		String old = smoker.getDescription();

		for (String taken : new String[] { net.getNode("Asia").getDescription(), "Habits" }) {
			typeAndEnter(panel().getTxtDescription(), taken);
			closeMessage();
			assertEquals(old, smoker.getDescription());
			assertFalse(pane.canUndo());
		}
		assertEquals("Habits", folderAfterSaving(old));
	}

	/** Lets the message come, which the field shows after the event, and closes it. The test runs on the event thread. */
	private static void closeMessage() {
		boolean[] closed = new boolean[1];
		javax.swing.Timer closer = new javax.swing.Timer(50, e -> {
			for (java.awt.Window each : java.awt.Window.getWindows()) {
				if (each instanceof javax.swing.JDialog && each.isShowing()) {
					each.dispose();
					closed[0] = true;
				}
			}
		});
		closer.start();
		EdtTestSupport.settle();
		closer.stop();
		assertTrue("a message says why", closed[0] || java.awt.GraphicsEnvironment.isHeadless()); // no dialogs without a display
	}

	/** @return the folder of Smoker after saving the network and opening the file again */
	private String folderAfterSaving(String description) throws Exception {
		File file = File.createTempFile("folders", ".net");
		file.deleteOnExit();
		new NetIO().save(file, net);
		ProbabilisticNetwork opened = (ProbabilisticNetwork) new NetIO().load(file);
		Node smoker = opened.getNode("Smoker");
		assertEquals(description, smoker.getDescription());
		return opened.getNodeHierarchy().findEntryOf(smoker).getParent().getLabel();
	}

	/**
	 * The + button adds a state (and grows the children's tables); undo takes it away and
	 * gives back exactly the tables there were; the panel shows the node's table again.
	 */
	@Test
	public void testUndoRedoAddStateButton() {
		Node smoker = select("Smoker");
		int states = smoker.getStatesSize();
		String before = signature();
		panel().getBtnAddState().doClick();
		assertEquals(states + 1, smoker.getStatesSize());
		String after = signature();
		assertUndoName(pane, "Add State", "Adicionar Estado");

		pane.undo();
		assertEquals(before, signature());
		assertEquals("the shown table has the old rows", states, shownTable().getRowCount());
		pane.redo();
		assertEquals(after, signature());
		assertEquals(states + 1, shownTable().getRowCount());
	}

	/** The − button throws values away; undo puts them back exactly. */
	@Test
	public void testUndoRemoveStateButtonRestoresValues() {
		Node smoker = select("Smoker");
		panel().getBtnAddState().doClick();
		PotentialTable table = ((ProbabilisticNode) smoker).getProbabilityFunction();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, (i + 1) / 10f); // values the removal will lose
		}
		String before = signature();
		panel().getBtnRemoveState().doClick();
		assertUndoName(pane, "Remove State", "Remover Estado");
		pane.undo();
		assertEquals(before, signature());
	}

	/**
	 * Typing values into two cells of the shown table, then undo once: both are back (one
	 * "Edit Table" step), and the shown table has the old values too.
	 */
	@Test
	public void testCellEditsInOneTableAreOneStep() {
		Node smoker = select("Smoker");
		PotentialTable table = ((ProbabilisticNode) smoker).getProbabilityFunction();
		float v0 = table.getValue(0), v1 = table.getValue(1);
		String before = signature();
		JTable shown = shownTable();
		shown.setValueAt("0.25", 0, 1); // what committing a cell editor does
		shown.setValueAt("0.75", 1, 1);
		assertEquals(0.25f, table.getValue(0), 1e-6f);
		assertEquals(0.75f, table.getValue(1), 1e-6f);
		String after = signature();
		assertUndoName(pane, "Edit Table", "Editar Tabela");

		pane.undo();
		assertEquals(before, signature());
		assertFalse("both cells were one step", pane.canUndo());
		assertEquals(v0, table.getValue(0), 0f);
		assertEquals(Float.parseFloat(shownTable().getValueAt(0, 1).toString().replace(',', '.')), v0, 1e-4f);
		pane.redo();
		assertEquals(after, signature());
	}

	/** Showing the table again (selecting the node) starts a new step. */
	@Test
	public void testShowingTheTableAgainStartsANewStep() {
		Node smoker = select("Smoker");
		PotentialTable table = ((ProbabilisticNode) smoker).getProbabilityFunction();
		shownTable().setValueAt("0.25", 0, 1);
		String afterFirst = signature();
		select("Asia");
		select("Smoker");
		shownTable().setValueAt("0.75", 1, 1);
		pane.undo();
		assertEquals(afterFirst, signature());
		assertTrue(pane.canUndo());
		assertEquals(0.25f, table.getValue(0), 1e-6f);
	}

	/** Renaming a state in the table's first column is its own "Rename State" step. */
	@Test
	public void testUndoRenameStateInTable() {
		Node smoker = select("Smoker");
		String old = smoker.getStateAt(0);
		shownTable().setValueAt("heavy", 0, 0);
		assertEquals("heavy", smoker.getStateAt(0));
		assertUndoName(pane, "Rename State", "Renomear Estado");
		pane.undo();
		assertEquals(old, smoker.getStateAt(0));
		pane.redo();
		assertEquals("heavy", smoker.getStateAt(0));
	}

	/** No node edit is recorded in compiled mode. */
	@Test
	public void testNothingRecordedWhenCompiled() {
		Node smoker = select("Smoker");
		window.setBCompiled(true);
		try {
			assertNull(pane.captureNodeForUndo(smoker));
			pane.recordingNodeEdit(smoker, "renameEdit", new Runnable() {
				public void run() {
				}
			});
		} finally {
			window.setBCompiled(false);
		}
		assertFalse(pane.canUndo());
	}

	/** A node no longer in the network (deleted) is not recorded, whatever still shows it. */
	@Test
	public void testNodeOutOfNetworkIsNotRecorded() {
		Node bronchitis = select("Bronchitis");
		pane.deleteSelection();
		assertNull(pane.captureNodeForUndo(bronchitis));
	}
}
