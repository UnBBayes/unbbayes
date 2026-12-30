package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Point;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.swing.JViewport;
import javax.swing.AbstractButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.StatusLine;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** <i>Arrange</i> puts an MFrag's nodes in rows by their kind, and one <i>Undo</i> puts them back (#3332). */
public class ArrangeTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");
	/** The examples with the largest MFrags and the most arcs. */
	private static final List<String> LARGE = Arrays.asList("CGU/FraudInPublicProcurement-v04.ubf", "HeparII/HeparII_01.ubf",
			"LahoreBombing/LahoreBombing39.ubf", "MSO/MSO.ubf", "Names/HubOnto.ubf", "PROGNOS/prognos2.ubf");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private int files;

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	/** Runs a step on the interface thread, and then what it left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Exception | Error e) {
				failed[0] = e;
			}
		});
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		}
		if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	private void open(File file, Locale language) throws Exception {
		model = new UbfIO().loadMebn(file);
		on(() -> {
			editor = new MEBNEditor(model, null, language);
			editor.setSize(1280, 780);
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

	private void show(MFrag mfrag) throws Exception {
		on(() -> editor.getModelTree().getCommands().open(mfrag));
	}

	private void arrange() {
		((AbstractButton) find(editor, "arrange")).doClick(0);
	}

	private String said() {
		return ((StatusLine) find(editor, "statusLine")).getText();
	}

	/** The status line's button. */
	private AbstractButton offer() {
		for (Component part : ((Container) find(editor, "statusLine")).getComponents()) {
			if (part instanceof AbstractButton && "Undo".equals(((AbstractButton) part).getText())) {
				return (AbstractButton) part;
			}
		}
		throw new AssertionError("no Undo in the status line");
	}

	private Rectangle body(Node node) {
		return ((MFragNodeShape) editor.getCanvas().getNodeUShape(node)).getBody();
	}

	private List<Node> drawn(MFrag mfrag) {
		List<Node> nodes = new ArrayList<>(mfrag.getNodes());
		nodes.removeIf(node -> !(editor.getCanvas().getNodeUShape(node) instanceof MFragNodeShape));
		return nodes;
	}

	/** Where the model and the canvas have each node, in the MFrag's order. */
	private List<List<Object>> places(MFrag mfrag) {
		List<List<Object>> places = new ArrayList<>();
		for (Node node : mfrag.getNodes()) {
			places.add(Arrays.asList(node.getPosition().x, node.getPosition().y,
					editor.getCanvas().getNodeUShape(node).getLocation()));
		}
		return places;
	}

	/** What the model's file says, without the lines about places and the file's own name. */
	private String content() throws Exception {
		File file = folder.newFile("model" + files++ + ".ubf");
		new UbfIO().save(file, model);
		StringBuilder text = new StringBuilder();
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
			text.append(line.contains("Position") || line.startsWith("%") || line.startsWith("PrOwl") ? "" : line + "\n");
		}
		return text.toString();
	}

	@Test
	public void theKindsAreInRowsAndNothingElseChanges() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		String before = content();
		for (MFrag mfrag : model.getDomainMFragList()) {
			show(mfrag);
			on(() -> {
				Node selected = mfrag.getNodes().get(0);
				editor.getController().selectNode(selected);
				arrange();
				assertEquals("Nodes arranged.", said());
				assertSame("the selection stays", selected, editor.getController().getSelection());
				for (Node one : drawn(mfrag)) {
					for (Node other : drawn(mfrag)) {
						if (Part.of(one) == Part.VARIABLE && Part.of(other) != Part.VARIABLE
								|| Part.of(one) == Part.CONTEXT && Part.of(other) == Part.INPUT
								|| Part.of(one) == Part.INPUT && Part.of(other) == Part.RESIDENT) {
							assertTrue(one + " is above " + other, body(one).getMaxY() < body(other).y);
						}
					}
				}
				Rectangle seen = editor.getCanvas().getVisibleRect();
				assertTrue("the first row shows", seen.intersects(editor.getCanvas().getContentBounds()));
			});
		}
		assertEquals("formulas, tables and arcs", before, content());
	}

	@Test
	public void inTheLargestMFragsNoNodeIsCoveredAndNoArcIsHidden() throws Exception {
		int hidden = 0, arcs = 0;
		for (String name : LARGE) {
			open(new File("../../examples/mebn/" + name), Locale.ENGLISH);
			for (MFrag mfrag : model.getDomainMFragList()) {
				show(mfrag);
				List<List<Object>> first = new ArrayList<>();
				on(() -> {
					arrange();
					List<Node> nodes = drawn(mfrag);
					for (int i = 0; i < nodes.size(); i++) {
						for (int k = i + 1; k < nodes.size(); k++) {
							Rectangle room = body(nodes.get(i));
							room.grow(15, 15);
							assertFalse(name + ": " + nodes.get(i) + " and " + nodes.get(k), room.intersects(body(nodes.get(k))));
						}
					}
					first.addAll(places(mfrag));
					arrange();
					assertEquals("The nodes were already arranged.", said());
					assertEquals("always the same places", first, places(mfrag));
				});
				for (Edge arc : mfrag.getEdges()) {
					Node from = arc.getOriginNode(), to = arc.getDestinationNode();
					if (from == to || !drawn(mfrag).contains(from) || !drawn(mfrag).contains(to)) {
						continue;
					}
					arcs++;
					assertTrue(arc + " points down", body(from).getMaxY() < body(to).y);
					for (Node node : drawn(mfrag)) {
						if (node != from && node != to && body(node).intersectsLine(body(from).getCenterX(), body(from).getCenterY(),
								body(to).getCenterX(), body(to).getCenterY())) {
							hidden++;
							break;
						}
					}
				}
			}
		}
		assertTrue(arcs + " arcs", arcs > 100);
		assertEquals("arcs behind a node, of " + arcs, 0, hidden);
	}

	@Test
	public void oneUndoPutsEveryNodeBack() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		on(() -> {
			List<List<Object>> before = places(mfrag);
			assertFalse(editor.getCanvas().canUndo());
			arrange();
			List<List<Object>> arranged = places(mfrag);
			assertFalse("they moved", before.equals(arranged));
			AbstractButton offer = offer();
			assertTrue(offer.isVisible());
			assertEquals("Undo", offer.getText());
			offer.doClick(0);
			assertEquals("in the model and on the canvas", before, places(mfrag));
			assertEquals("Undone: Arrange.", said());
			assertTrue(editor.getCanvas().canRedo());
			editor.getCanvas().redo();
			assertEquals(arranged, places(mfrag));
			editor.getEditableCanvas().undo(); // what the Edit menu does
			assertEquals(before, places(mfrag));
			editor.getCanvas().resetGraph();
			assertEquals("also when it is drawn again", before, places(mfrag));
		});
	}

	@Test
	public void theOfferGoesWithTheNextChange() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		on(this::arrange);
		on(() -> assertTrue("arranging isn't a change of its own", editor.getCanvas().canUndo()));
		on(() -> editor.getModelTree().getCommands().rename(mfrag.getResidentNodeList().get(0), "Another"));
		on(() -> assertFalse("after an edit", editor.getCanvas().canUndo()));
		show(model.getMFragByName("Zone_MFrag"));
		on(this::arrange);
		show(mfrag);
		on(() -> {
			assertEquals("Ready.", said());
			assertFalse(offer().isVisible());
			assertTrue("the step knows its MFrag", editor.getCanvas().canUndo());
			editor.getCanvas().undo();
			assertEquals("and shows it", "Zone_MFrag", editor.getController().getCurrentMFrag().getName());
		});
	}

	/** What fits between the margins needs no bar. */
	@Test
	public void anArrangementThatFitsHasNoBar() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		for (MFrag mfrag : model.getDomainMFragList()) {
			show(mfrag);
			on(this::arrange);
			on(() -> {
				JScrollPane pane = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, editor.getCanvas());
				int right = drawn(mfrag).stream().mapToInt(node -> body(node).x + body(node).width).max().getAsInt();
				assertEquals(mfrag + " ends at " + right, right + NodeRows.MARGIN > pane.getViewport().getWidth(),
						pane.getHorizontalScrollBar().isVisible());
			});
		}
	}

	/** A drag is a step of its own: <i>Undo</i> takes it back, and the one after it takes back <i>Arrange</i> (#4917). */
	@Test
	public void aDragIsOneStepOfItsOwn() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		List<List<Object>> opened = places(mfrag);
		on(this::arrange);
		Component shape = editor.getCanvas().getNodeUShape(mfrag.getResidentNodeList().get(0));
		List<List<Object>> arranged = places(mfrag);
		model.markSaved();
		on(() -> drag(shape, 15, 200));
		on(() -> {
			List<List<Object>> moved = places(mfrag);
			assertFalse("the node moved", arranged.equals(moved));
			assertTrue("closing asks to save", model.hasUnsavedChanges());
			assertFalse(offer().isVisible());
			assertEquals("Ready.", said());
			String name = "move of " + mfrag.getResidentNodeList().get(0).getName();
			assertEquals("Undo " + name, editor.getCanvas().getUndoManager().getUndoPresentationName());
			editor.getCanvas().undo();
			assertEquals("Undone: " + name + ".", said());
			assertEquals("the drag goes back first", arranged, places(mfrag));
			assertFalse("the file is as before", model.hasUnsavedChanges());
			editor.getCanvas().redo();
			assertEquals(moved, places(mfrag));
			editor.getCanvas().undo();
			editor.getCanvas().undo();
			assertEquals("then Arrange", opened, places(mfrag));
		});
	}

	/** A click, or a drag that ends where it began, adds no step; <i>Undo</i> of a drag opens its MFrag. */
	@Test
	public void aDragBackAddsNothingAndUndoOpensTheMFrag() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		Component shape = editor.getCanvas().getNodeUShape(mfrag.getResidentNodeList().get(0));
		List<List<Object>> opened = places(mfrag);
		model.markSaved();
		on(() -> {
			int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
			mouse(shape, MouseEvent.MOUSE_PRESSED, x, y);
			mouse(shape, MouseEvent.MOUSE_DRAGGED, x + 15, y + 200);
			mouse(shape, MouseEvent.MOUSE_DRAGGED, x - 15, y - 200);
			mouse(shape, MouseEvent.MOUSE_RELEASED, x, y);
		});
		on(() -> {
			assertEquals(opened, places(mfrag));
			assertFalse("no step", editor.getCanvas().canUndo());
			assertFalse("and no change", model.hasUnsavedChanges());
		});
		on(() -> drag(shape, 15, 200));
		show(model.getMFragByName("Zone_MFrag"));
		on(() -> {
			editor.getEditableCanvas().undo();
			assertEquals("Starship_MFrag", editor.getController().getCurrentMFrag().getName());
			assertEquals(opened, places(mfrag));
		});
	}

	/** A drag of several nodes, <i>Align</i> and <i>Distribute</i> are one step each, and <i>Undo</i> leaves the file as it was. */
	@Test
	public void aGroupAlignAndDistributeAreOneStepEach() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		List<UShape> chosen = new ArrayList<UShape>();
		on(() -> drawn(mfrag).stream().limit(3).forEach(node -> {
			UShape shape = editor.getCanvas().getNodeUShape(node);
			shape.setState(UShape.STATE_SELECTED, null);
			chosen.add(shape);
		}));
		String saved = saved();
		List<List<Object>> opened = places(mfrag);
		List<Runnable> moves = Arrays.<Runnable>asList(() -> drag(chosen.get(0), 40, 150),
				() -> editor.getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_LEFT),
				() -> editor.getCanvas().redistributeUShapeProbabilisticNodeVertically());
		List<String> names = new ArrayList<String>(Arrays.asList("Undo move of 3 nodes", "Undo alignment of 3 nodes",
				"Undo spacing of 3 nodes"));
		for (Runnable move : moves) {
			on(() -> {
				chosen.forEach(shape -> shape.setState(UShape.STATE_SELECTED, null));
				move.run();
			});
			on(() -> assertFalse("something moved", opened.equals(places(mfrag))));
			on(() -> {
				assertEquals(names.remove(0), editor.getCanvas().getUndoManager().getUndoPresentationName());
				editor.getCanvas().undo();
				assertEquals("one step", opened, places(mfrag));
				assertFalse(editor.getCanvas().canUndo());
			});
			assertEquals(saved, saved());
		}
	}

	/** A click moves nothing, so it doesn't scroll either. */
	@Test
	public void aClickLeavesTheViewWhereItIs() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		Component shape = editor.getCanvas().getNodeUShape(mfrag.getResidentNodeList().get(0));
		on(() -> drag(shape, 1500, 1500)); // the canvas grows past the view
		Point[] scrolled = new Point[1];
		on(() -> {
			JViewport view = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, editor.getCanvas());
			view.setViewPosition(new Point(700, 600));
			scrolled[0] = view.getViewPosition();
		});
		assertFalse(scrolled[0].equals(new Point()));
		on(() -> {
			int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
			mouse(shape, MouseEvent.MOUSE_PRESSED, x, y);
			mouse(shape, MouseEvent.MOUSE_RELEASED, x, y);
		});
		on(() -> assertEquals(scrolled[0],
				((JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, editor.getCanvas())).getViewPosition()));
	}

	/** A context node has no name to show, so its step is called by its condition, cut to fit. */
	@Test
	public void theStepOfAContextNodeHasItsCondition() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ContextNode context : mfrag.getContextNodeList()) {
				show(mfrag);
				on(() -> drag(editor.getCanvas().getNodeUShape(context), 25, 120));
				on(() -> {
					String name = editor.getCanvas().getUndoManager().getUndoPresentationName();
					String condition = Part.label(context, new Words(Locale.ENGLISH));
					assertTrue(name, name.startsWith("Undo move of ") && name.length() <= "Undo ".length() + 40);
					assertTrue(name, ("Undo move of " + condition).startsWith(name.replace("\u2026", "")));
				});
			}
		}
	}

	/** @return the model as its file has it */
	private String saved() throws Exception {
		File file = new File(folder.newFolder(), "model.ubf");
		on(() -> new UbfIO().saveMebn(file, model));
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	private static void drag(Component shape, int across, int down) {
		int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
		mouse(shape, MouseEvent.MOUSE_PRESSED, x, y);
		mouse(shape, MouseEvent.MOUSE_DRAGGED, x + across, y + down);
		mouse(shape, MouseEvent.MOUSE_RELEASED, x, y);
	}

	private static void mouse(Component at, int what, int x, int y) {
		at.dispatchEvent(new MouseEvent(at, what, 0, InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
	}

	@Test
	public void itIsOffWhileEditingIsPausedAndSpeaksPortuguese() throws Exception {
		open(STAR_TREK, new Locale("pt"));
		show(model.getMFragByName("Starship_MFrag"));
		on(() -> {
			AbstractButton button = (AbstractButton) find(editor, "arrange");
			assertEquals("Organizar", button.getText());
			assertTrue("with the keyboard too", button.isFocusable());
			arrange();
			assertEquals("N\u00f3s organizados.", said());
			assertEquals("Organizar n\u00f3s", ((AbstractButton) editor.getCanvas().menuOfEmptyPlace().getComponent(0)).getText());
			editor.setEditingPaused(true);
			assertFalse(button.isEnabled());
			assertFalse("nor is Undo there", editor.getCanvas().canUndo());
			assertFalse(editor.getCanvas().menuOfEmptyPlace().getComponent(0).isEnabled());
			editor.setEditingPaused(false);
			assertTrue(button.isEnabled() && editor.getCanvas().canUndo());
		});
	}

	@Test
	public void theEditMenuHasNoCanvasWithoutAnMFrag() throws Exception {
		on(() -> assertNull(new MEBNEditor(new MultiEntityBayesianNetwork("empty"), null, Locale.ENGLISH).getEditableCanvas()));
	}
}
