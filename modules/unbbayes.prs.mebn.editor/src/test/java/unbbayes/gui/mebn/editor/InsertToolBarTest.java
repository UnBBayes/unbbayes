package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.WordTool;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** The tool bar above the canvas: it adds nodes, arcs and MFrags, and deletes them (#2878). */
public class InsertToolBarTest {

	private interface Step {
		void run() throws Exception;
	}

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** One new model with an empty MFrag; a test that needs more draws it. */
	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		model = new MultiEntityBayesianNetwork("Drawing");
		open(Locale.ENGLISH);
		on(() -> press("toolMFrag"));
	}

	private void open(Locale locale) throws Exception {
		on(() -> {
			editor = new MEBNEditor(model, null, locale);
			editor.setSize(1280, 700);
			layOut(editor);
		});
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private WordTool tool(String name) {
		return (WordTool) find(editor, name);
	}

	private void press(String name) {
		tool(name).doClick(0);
	}

	private String said() {
		return editor.getStatus().getText();
	}

	private MFrag mfrag() {
		return editor.getController().getCurrentMFrag();
	}

	private void clickCanvas(int x, int y) {
		send(editor.getCanvas(), MouseEvent.MOUSE_CLICKED, x, y);
	}

	private static void send(Component to, int what, int x, int y) {
		to.dispatchEvent(new MouseEvent(to, what, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
	}

	/** @return the node that a click with this tool adds */
	private Node draw(String tool, int x, int y) {
		List<Node> before = new ArrayList<>(mfrag().getNodes());
		press(tool);
		clickCanvas(x, y);
		for (Node node : mfrag().getNodes()) {
			if (before.stream().noneMatch(one -> one == node)) {
				assertEquals(before.size() + 1, mfrag().getNodes().size());
				return node;
			}
		}
		throw new AssertionError(tool + " added nothing: " + said());
	}

	private UShape shape(Node node) {
		return editor.getCanvas().getNodeUShape(node);
	}

	/** Drags from the middle of one node to the middle of another, with the events that the mouse gives the first one. */
	private void drag(Node from, Node to) {
		UShape start = shape(from), end = shape(to);
		int x = start.getWidth() / 2, y = start.getHeight() / 2;
		int toX = end.getX() + end.getWidth() / 2 - start.getX(), toY = end.getY() + end.getHeight() / 2 - start.getY();
		send(start, MouseEvent.MOUSE_PRESSED, x, y);
		send(start, MouseEvent.MOUSE_DRAGGED, toX, toY);
		send(start, MouseEvent.MOUSE_RELEASED, toX, toY);
	}

	private void key(int code) {
		Component canvas = editor.getCanvas();
		for (int what : new int[] {KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
			for (java.awt.event.KeyListener listener : canvas.getKeyListeners()) {
				KeyEvent event = new KeyEvent(canvas, what, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
				if (what == KeyEvent.KEY_PRESSED) {
					listener.keyPressed(event);
				} else {
					listener.keyReleased(event);
				}
			}
		}
	}

	@Test
	public void theToolsAreInTheOrderOfTheDesignInBothLanguages() throws Exception {
		for (Object[] language : new Object[][] {
				{Locale.ENGLISH, "Select, MFrag, Resident, Input, Context, Variable, Arc, More nodes, Delete"},
				{new Locale("pt"), "Sele\u00e7\u00e3o, MFrag, Residente, Entrada, Contexto, Vari\u00e1vel, Arco, Mais n\u00f3s, Excluir"}}) {
			open((Locale) language[0]);
			on(() -> {
				List<String> words = new ArrayList<>();
				for (Component tool : ((Container) find(editor, "tools")).getComponents()) {
					if (tool instanceof WordTool) {
						words.add(((WordTool) tool).getText());
						assertEquals(((WordTool) tool).getText(), tool.getAccessibleContext().getAccessibleName());
					}
				}
				assertEquals(language[1], String.join(", ", words));
				assertTrue("its word is the first to go", tool("toolDelete").losesWordFirst());
			});
		}
	}

	@Test
	public void eachToolDrawsItsKindWhereTheUserClicks() throws Exception {
		on(() -> {
			String[] tools = {"toolResident", "toolInput", "toolContext", "toolVariable"};
			Part[] kinds = {Part.RESIDENT, Part.INPUT, Part.CONTEXT, Part.VARIABLE};
			for (int i = 0; i < tools.length; i++) {
				int x = 200 + 250 * (i % 2), y = 150 + 150 * (i / 2);
				Node added = draw(tools[i], x, y);
				assertSame(kinds[i], Part.of(added));
				Rectangle body = ((MFragNodeShape) shape(added)).getBody();
				assertTrue(tools[i] + " " + body, new Point(x, y).distance(body.getCenterX(), body.getCenterY()) <= 1);
				assertTrue("the model has the place", ((MFragNodeShape) shape(added)).isWhereTheModelSays());
				assertEquals(Collections.singletonList(added), editor.getController().getSelectedNodes());
				assertTrue("it stays on", tool(tools[i]).isSelected());
				assertTrue(said(), said().startsWith("Added to " + mfrag().getName() + ": "));
			}
			Node second = draw("toolResident", 200, 150);
			assertFalse("it covers no other", shape(mfrag().getNodes().get(0)).getBounds().equals(shape(second).getBounds()));
			assertTrue(NodeSpreadAll.apart(editor.getCanvas()));
		});
	}

	/** Whether the nodes on a canvas have room between them. */
	private static final class NodeSpreadAll {
		static boolean apart(Container canvas) {
			List<Rectangle> bodies = new ArrayList<>();
			for (Component shape : canvas.getComponents()) {
				if (shape instanceof MFragNodeShape) {
					Rectangle body = ((MFragNodeShape) shape).getBody();
					if (bodies.stream().anyMatch(body::intersects)) {
						return false;
					}
					bodies.add(body);
				}
			}
			return true;
		}
	}

	@Test
	public void theMFragToolAddsOneAndOpensIt() throws Exception {
		on(() -> {
			MFrag first = mfrag();
			press("toolMFrag");
			assertEquals(2, model.getDomainMFragList().size());
			assertFalse(first == mfrag());
			assertTrue("it acts at once, so Select stays on", tool("toolSelect").isSelected());
		});
	}

	@Test
	public void aDragWithTheArcToolAddsAnArcOnce() throws Exception {
		on(() -> {
			Node parent = draw("toolResident", 200, 150), child = draw("toolResident", 500, 350);
			press("toolArc");
			assertEquals("Drag from the parent node to the child node. Esc goes back to Select.", said());
			Point before = shape(parent).getLocation();
			key(KeyEvent.VK_SHIFT); // Core forgets what a drag does when a key is let go
			drag(parent, child);
			assertEquals(1, mfrag().getEdges().size());
			Edge arc = mfrag().getEdges().get(0);
			assertSame(parent, arc.getOriginNode());
			assertSame(child, arc.getDestinationNode());
			assertEquals(Arrays.asList(parent), ((ResidentNode) child).getResidentNodeFatherList());
			assertEquals("the drag moved no node", before, shape(parent).getLocation());
			assertTrue(said(), said().startsWith("Added an arc: "));

			drag(parent, child);
			assertTrue(said(), said().startsWith("There is already an arc from "));
			drag(child, parent);
			assertTrue(said(), said().endsWith("so an arc back would make a circle."));
			drag(parent, parent);
			assertEquals("Drag from the parent node to the child node. Esc goes back to Select.", said());
			assertEquals(1, mfrag().getEdges().size());
		});
	}

	@Test
	public void anArcEndsAtAResidentNodeAndSaysSo() throws Exception {
		on(() -> {
			Node resident = draw("toolResident", 200, 150), input = draw("toolInput", 500, 150);
			Node context = draw("toolContext", 200, 350), variable = draw("toolVariable", 500, 350);
			press("toolArc");
			for (Node[] ends : new Node[][] {{resident, input}, {resident, context}, {context, resident}, {variable, resident}}) {
				drag(ends[0], ends[1]);
				assertEquals("An arc goes from a resident or input node to a resident node.", said());
			}
			assertTrue(mfrag().getEdges().isEmpty());
			drag(input, resident);
			assertEquals(1, mfrag().getEdges().size());
			assertEquals(Arrays.asList(input), ((ResidentNode) resident).getParentInputNodesList());
		});
	}

	@Test
	public void aNodeOfAPluginComesFromTheMenu() throws Exception {
		on(() -> {
			JPopupMenu menu = openMoreNodes();
			AbstractButton identity = (AbstractButton) find(menu, "nodeType.Identity node");
			assertNotNull("MEBN brings one itself", identity);
			identity.doClick(0);
			assertTrue(tool("toolMore").isSelected());
			assertFalse(tool("toolSelect").isSelected());
			assertTrue(said(), said().startsWith("Identity node: "));
			clickCanvas(300, 200);
			assertEquals(1, mfrag().getNodes().size());
			Node added = mfrag().getNodes().get(0);
			assertTrue(added instanceof IdentityNode);
			assertNotNull(shape(added));
			assertEquals(Collections.singletonList(added), editor.getController().getSelectedNodes());
			assertTrue(model.getNamesUsed().contains(added.getName()));
		});
	}

	/** <i>Arrange</i> (#3332) moves a plug-in's node too: one without arcs goes with the context nodes. */
	@Test
	public void arrangeMovesTheNodeOfAPlugin() throws Exception {
		on(() -> {
			((AbstractButton) find(openMoreNodes(), "nodeType.Identity node")).doClick(0);
			clickCanvas(300, 500);
			Node identity = mfrag().getNodes().get(0);
			Node resident = draw("toolResident", 300, 100), variable = draw("toolVariable", 300, 300);
			java.awt.Point before = shape(identity).getLocation();
			((AbstractButton) find(editor, "arrange")).doClick(0);
			assertTrue(shape(variable).getY() + shape(variable).getHeight() <= shape(identity).getY());
			assertTrue(shape(identity).getY() + shape(identity).getHeight() <= shape(resident).getY());
			assertEquals("the model has its place", shape(identity).getY(), identity.getPosition().y, 0);
			editor.getCanvas().undo();
			assertEquals(before, shape(identity).getLocation());
		});
	}

	/** Fills the menu as opening it does, without a window. */
	private JPopupMenu openMoreNodes() {
		JPopupMenu[] found = new JPopupMenu[1];
		InsertToolBar bar = (InsertToolBar) find(editor, "tools");
		found[0] = bar.getNodeTypeMenu();
		for (PopupMenuListener listener : found[0].getPopupMenuListeners()) {
			listener.popupMenuWillBecomeVisible(new PopupMenuEvent(found[0]));
		}
		return found[0];
	}

	@Test
	public void deleteTakesTheSelectedNodesAndArcs() throws Exception {
		on(() -> {
			press("toolDelete");
			assertEquals("the new MFrag has nothing selected", "Select a node or an arc to delete.", said());
			Node parent = draw("toolResident", 200, 150), child = draw("toolResident", 500, 350);
			press("toolArc");
			drag(parent, child);
			String arcName = "Deleted the arc " + Part.label(parent, new Words(Locale.ENGLISH)) + " \u2192 "
					+ Part.label(child, new Words(Locale.ENGLISH)) + ".";
			editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
			line().setState(UShape.STATE_SELECTED, null);
			press("toolDelete");
			assertEquals(arcName, said());
			assertTrue(mfrag().getEdges().isEmpty());
			assertTrue(((ResidentNode) child).getResidentNodeFatherList().isEmpty());
			assertEquals(2, mfrag().getNodes().size());

			drag(parent, child);
			for (Component shape : editor.getCanvas().getComponents()) {
				((UShape) shape).setState(UShape.STATE_SELECTED, null);
			}
			key(KeyEvent.VK_DELETE);
			assertEquals("Deleted 3 nodes and arcs.", said());
			assertTrue(mfrag().getNodes().isEmpty());
			assertTrue(mfrag().getEdges().isEmpty());
			assertTrue(editor.getController().getSelectedNodes().isEmpty());
			assertFalse("the name is free again", model.getNamesUsed().contains(parent.getName()));
		});
	}

	private UShapeLine line() {
		for (Component shape : editor.getCanvas().getComponents()) {
			if (shape instanceof UShapeLine) {
				return (UShapeLine) shape;
			}
		}
		throw new AssertionError("no arc is drawn");
	}

	@Test
	public void aPauseGoesBackToSelectAndTheOtherToolsSayWhy() throws Exception {
		on(() -> {
			press("toolArc");
			editor.setEditingPaused(true);
			assertEquals("Working out the answer. You can change the model when it is done.", said());
			assertTrue(tool("toolSelect").isSelected());
			for (String name : new String[] {"toolMFrag", "toolResident", "toolArc", "toolMore", "toolDelete"}) {
				assertFalse(name, tool(name).isEnabled());
				assertEquals("Working out the answer. You can change the model when it is done.", tool(name).getToolTipText());
			}
			assertTrue(tool("toolSelect").isEnabled());
			key(KeyEvent.VK_DELETE);
			assertEquals("Working out the answer. You can change the model when it is done.", said());
			editor.setEditingPaused(false);
			assertEquals("Ready.", said());
			assertTrue(tool("toolArc").isEnabled());
			assertNull(tool("toolArc").getToolTipText());
		});
	}

	@Test
	public void whatIsDrawnIsStillThereAfterSaving() throws Exception {
		File file = File.createTempFile("drawn", ".ubf");
		try {
			on(() -> {
				Node input = draw("toolInput", 200, 150), child = draw("toolResident", 500, 350);
				press("toolArc");
				drag(input, child);
			});
			new UbfIO().saveMebn(file, model);
			MFrag read = new UbfIO().loadMebn(file).getDomainMFragList().get(0);
			assertEquals(2, read.getNodes().size());
			assertEquals(1, read.getEdges().size());
			assertTrue(read.getEdges().get(0).getOriginNode() instanceof InputNode);
		} finally {
			file.delete();
			new File(file.getPath().replace(".ubf", ".owl")).delete();
		}
	}
}
