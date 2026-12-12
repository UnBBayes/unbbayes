package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The table panel above the canvas and the shapes on it after undo, redo and delete (issue
 * #12): the panel must not keep showing a node that is no longer in the network (it used
 * to show, e.g., C1 after "Add Node" was undone), and must show a node's table as it is
 * now; a shape redrawn away must not move its node.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class UndoTablePanelTest {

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

	private PNEditionPane panel() {
		return window.getNetWindowEdition();
	}

	private JTable shownTable() {
		return panel().getTable().getTable();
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

	/** Clicks the canvas with the "add node" tool, as a user would. */
	private void clickToAddNode(int x, int y) {
		pane.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		try {
			pane.mouseClicked(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_CLICKED,
					0L, 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
		} finally {
			pane.setAction(GraphAction.NONE);
		}
	}

	/**
	 * Bug: after undoing "Add Node", the panel still showed the removed node's table (e.g.
	 * C1). Now it is cleared, name and description fields included.
	 */
	@Test
	public void testUndoAddNodeClearsThePanel() {
		int count = net.getNodeCount();
		clickToAddNode(900, 900);
		Node added = net.getNodes().get(count);
		assertSame("adding shows the new node", added, window.getTableOwner());
		assertEquals(added.getName(), panel().getTxtName().getText());

		pane.undo();
		assertNull("the panel no longer shows the removed node", window.getTableOwner());
		assertEquals("", panel().getTxtName().getText());
		assertEquals("", panel().getTxtDescription().getText());
		assertEquals(0, shownTable().getRowCount());

		// typing a name now changes nothing (no node is selected)
		typeAndEnter(panel().getTxtName(), "Ghost");
		assertNull(net.getNode("Ghost"));
		assertFalse(added.getName().equals("Ghost"));
	}

	/** Same after redoing a delete of the node shown. */
	@Test
	public void testRedoDeleteClearsThePanel() {
		select("Bronchitis");
		pane.deleteSelection();
		pane.undo();
		select("Bronchitis");
		pane.redo();
		assertNull(window.getTableOwner());
	}

	/**
	 * Deleting the node shown clears the panel too, so its table cannot be edited while the
	 * node is out of the network.
	 */
	@Test
	public void testDeleteClearsThePanel() {
		select("Bronchitis");
		pane.deleteSelection();
		assertNull(window.getTableOwner());
		assertEquals("", panel().getTxtName().getText());
	}

	/** Undoing a paste of the node shown clears the panel. */
	@Test
	public void testUndoPasteClearsThePanel() {
		pane.setPasteWarningHandler(null);
		select("Dyspnoea");
		pane.copySelection();
		pane.pasteFromClipboard();
		Node copy = net.getNode("Dyspnoea_1");
		assertNotNull(copy);
		select("Dyspnoea_1");
		pane.undo();
		assertNull(window.getTableOwner());
	}

	/**
	 * If the node shown is still there after undo, its table is rebuilt: undoing an arc
	 * into it shows the smaller table at once.
	 */
	@Test
	public void testUndoArcRefreshesTheShownTable() {
		Node dyspnoea = net.getNode("Dyspnoea");
		select("Asia");
		UShape target = pane.getNodeUShape(dyspnoea);
		pane.setState(unbbayes.draw.UCanvas.STATE_CONNECT_COMP);
		try {
			pane.onDrawConnectLineReleased(null, target.getX() + target.getWidth() / 2,
					target.getY() + target.getHeight() / 2);
		} finally {
			pane.setState(unbbayes.draw.UCanvas.STATE_NONE);
		}
		select("Dyspnoea");
		int columnsWithArc = shownTable().getColumnCount();
		pane.undo();
		assertSame(dyspnoea, window.getTableOwner());
		assertTrue("the shown table lost the Asia columns",
				shownTable().getColumnCount() < columnsWithArc);
	}

	/**
	 * Undo and redo redraw every shape. A shape taken off the canvas that way may still get
	 * a late "moved" event; it must not write its old position back into the node (seen as
	 * redo of a move that did not stick).
	 */
	@Test
	public void testRemovedShapeDoesNotMoveItsNode() {
		Node asia = net.getNode("Asia");
		UShape old = pane.getNodeUShape(asia);
		pane.update(); // redraws: old is no longer on the canvas
		assertNull(old.getParent());
		double x = asia.getPosition().x;
		old.setLocation(old.getX() + 50, old.getY());
		old.componentMoved(new java.awt.event.ComponentEvent(old, java.awt.event.ComponentEvent.COMPONENT_MOVED));
		assertEquals(x, asia.getPosition().x, 0.5);
		int width = asia.getWidth();
		old.setSize(old.getWidth() + 30, old.getHeight());
		old.componentResized(new java.awt.event.ComponentEvent(old, java.awt.event.ComponentEvent.COMPONENT_RESIZED));
		assertEquals(width, asia.getWidth());
	}
}
