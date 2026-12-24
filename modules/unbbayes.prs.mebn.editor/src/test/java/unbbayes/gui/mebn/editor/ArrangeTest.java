package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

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

import javax.swing.AbstractButton;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.StatusLine;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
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
			assertEquals("Ready.", said());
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
			assertFalse("in another MFrag", editor.getCanvas().canUndo());
			assertEquals("Ready.", said());
			assertFalse(offer().isVisible());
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

	/** <i>Undo</i> never takes back what the user did after arranging: moving a node ends the offer, and a late click does nothing. */
	@Test
	public void theOfferGoesWhenANodeIsMoved() throws Exception {
		open(STAR_TREK, Locale.ENGLISH);
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		show(mfrag);
		on(this::arrange);
		Component shape = editor.getCanvas().getNodeUShape(mfrag.getResidentNodeList().get(0));
		List<List<Object>> arranged = places(mfrag);
		on(() -> {
			int x = shape.getWidth() / 2, y = shape.getHeight() / 2;
			mouse(shape, MouseEvent.MOUSE_PRESSED, x, y);
			mouse(shape, MouseEvent.MOUSE_DRAGGED, x + 15, y + 200);
			mouse(shape, MouseEvent.MOUSE_RELEASED, x, y);
		});
		on(() -> {
			List<List<Object>> moved = places(mfrag);
			assertFalse("the node moved", arranged.equals(moved));
			assertFalse(offer().isVisible());
			assertEquals("Ready.", said());
			editor.getCanvas().undo();
			assertEquals("nothing goes back", moved, places(mfrag));
		});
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
