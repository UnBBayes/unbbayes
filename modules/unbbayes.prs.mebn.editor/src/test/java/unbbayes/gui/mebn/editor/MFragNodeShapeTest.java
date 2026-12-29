package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.JButton;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeNameFit;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.gui.StatusLine;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.StateLink;

/** The nodes on the new editor's canvas: what they say, how they look, and that they leave the model alone (#2878). */
public class MFragNodeShapeTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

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

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		on(() -> show(new MEBNEditor(model, null, Locale.ENGLISH)));
	}

	private void show(MEBNEditor shown) {
		editor = shown;
		editor.setSize(1280, 700);
		layOut(editor);
	}

	private static void layOut(Container parent) {
		parent.doLayout();
		for (Component child : parent.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	private MFrag mfrag(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag.getName().equals(name)) {
				return mfrag;
			}
		}
		throw new AssertionError("no MFrag " + name);
	}

	/** Opens an MFrag as a click in the tree does. */
	private void show(MFrag mfrag) throws Exception {
		on(() -> {
			JTree tree = editor.getModelTree().getTree();
			for (int row = 0; row < tree.getRowCount(); row++) {
				Object shown = tree.getPathForRow(row).getLastPathComponent();
				if (tree.convertValueToText(shown, false, false, false, row, false).equals(mfrag.getName())) {
					tree.setSelectionRow(row);
				}
			}
			assertSame(mfrag, editor.getController().getCurrentMFrag());
			assertFalse(mfrag.getNodes().isEmpty());
			for (Node node : mfrag.getNodes()) {
				assertNotNull(node.getName(), shape(node));
			}
		});
	}

	private MFragNodeShape shape(Node node) {
		return (MFragNodeShape) editor.getCanvas().getNodeUShape(node);
	}

	private static void paint(Component component) {
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.printAll(g);
		g.dispose();
	}

	/** @return where each node of the model is and how large, as a file would keep it */
	private List<String> places() {
		List<String> places = new ArrayList<>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (Node node : mfrag.getNodes()) {
				places.add(node.getName() + " " + node.getPosition().x + " " + node.getPosition().y + " " + node.getWidth() + " "
						+ node.getHeight());
			}
		}
		return places;
	}

	@Test
	public void lookingAtAModelDoesNotChangeIt() throws Exception {
		List<String> before = places();
		for (MFrag mfrag : model.getDomainMFragList()) {
			show(mfrag);
			on(() -> paint(editor));
		}
		assertEquals(before, places());
	}

	@Test
	public void aMovedNodeTellsTheModel() throws Exception {
		Node node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> shape(node).setLocation(321, 234));
		on(() -> {
			assertEquals(321, node.getPosition().x, 0);
			assertEquals(234, node.getPosition().y, 0);
		});
	}

	/** Room for every node in every model that comes with MEBN, and none of them is changed by it. */
	@Test
	public void noNodeCoversAnotherInTheExamples() throws Exception {
		List<File> files = new ArrayList<>();
		try (java.util.stream.Stream<java.nio.file.Path> all = java.nio.file.Files.walk(new File("examples/mebn").toPath())) {
			all.filter(path -> path.toString().endsWith(".ubf")).sorted().forEach(path -> files.add(path.toFile()));
		}
		assertTrue(files.toString(), files.size() >= 7);
		int moved = 0;
		for (File file : files) {
			model = new UbfIO().loadMebn(file);
			model.startTrackingChanges();
			on(() -> show(new MEBNEditor(model, null, Locale.ENGLISH)));
			List<String> before = places();
			for (MFrag mfrag : model.getDomainMFragList()) {
				if (mfrag.getNodes().isEmpty()) {
					continue;
				}
				show(mfrag);
				int[] here = new int[1];
				on(() -> here[0] = assertSpread(file.getName() + ", " + mfrag.getName(), mfrag));
				moved += here[0];
			}
			assertEquals(file.getName(), before, places());
			assertFalse(file.getName(), model.hasUnsavedChanges());
		}
		assertTrue("the examples have nodes that needed room", moved > 0);
	}

	/** @return how many nodes are shown somewhere else than in the model */
	private int assertSpread(String where, MFrag mfrag) {
		int moved = 0;
		List<Node> nodes = new ArrayList<>(mfrag.getNodes());
		for (int i = 0; i < nodes.size(); i++) {
			Node node = nodes.get(i);
			moved += shape(node).getX() == Math.max(0, (int) node.getPosition().x)
					&& shape(node).getY() == Math.max(0, (int) node.getPosition().y) ? 0 : 1;
			for (Node other : nodes.subList(i + 1, nodes.size())) {
				assertFalse(where + ": " + node.getName() + " and " + other.getName(),
						NodeSpread.areClose(shape(node).getBody(), shape(other).getBody()));
			}
		}
		return moved;
	}

	/** What the user sees is what a file gets, once the user arranges the nodes. */
	@Test
	public void movingOneNodeKeepsThePlacesOfAll() throws Exception {
		MFrag mfrag = mfrag("SensorReport_MFrag");
		show(mfrag);
		Node node = mfrag.getResidentNodeList().get(0);
		int[] waiting = new int[1];
		on(() -> waiting[0] = assertSpread("before", mfrag));
		assertTrue("some nodes needed room", waiting[0] > 0);
		on(() -> shape(node).setLocation(shape(node).getX(), shape(node).getY() + 60));
		on(() -> assertEquals("the model has every place now", 0, assertSpread("after", mfrag)));
	}

	/** As in ProcurementRedFlags.ubf, a PR-OWL 2 file that this module's tests can't read. */
	@Test
	public void anMFragThatNobodyArrangedGetsRows() throws Exception {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (Node node : mfrag.getNodes()) {
				node.setPosition(100, 100);
			}
		}
		on(() -> show(new MEBNEditor(model, null, Locale.ENGLISH)));
		int checked = 0;
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag.getOrdinaryVariableList().isEmpty() || mfrag.getResidentNodeList().isEmpty()) {
				continue;
			}
			show(mfrag);
			on(() -> {
				for (Node variable : mfrag.getOrdinaryVariableList()) {
					for (Node resident : mfrag.getResidentNodeList()) {
						assertTrue(shape(variable).getY() < shape(resident).getY());
					}
				}
				int arcs = 0;
				for (Component line : editor.getCanvas().getComponents()) {
					if (line instanceof UShapeLine) {
						Edge edge = ((UShapeLine) line).getEdge();
						Rectangle painted = line.getBounds();
						// Core draws no arc from a node to itself
						assertTrue(edge.toString(), edge.getOriginNode() == edge.getDestinationNode()
								|| painted.intersects(shape(edge.getOriginNode()).getBounds())
								&& painted.intersects(shape(edge.getDestinationNode()).getBounds()));
						arcs++;
					}
				}
				assertEquals(mfrag.getEdges().size(), arcs);
				for (Node node : mfrag.getNodes()) {
					for (Node child : node.getChildren()) {
						assertTrue(node + " to " + child, node == child || shape(node).getY() < shape(child).getY());
					}
				}
			});
			checked++;
		}
		assertTrue(checked > 0);
	}

	/** Two nodes on one spot aren't a reason to undo the places that somebody chose for the others. */
	@Test
	public void twoNodesOnOneSpotLeaveTheOthersWhereTheyAre() throws Exception {
		MFrag mfrag = mfrag("Starship_MFrag");
		List<Node> nodes = mfrag.getNodes();
		assertTrue(nodes.size() >= 12);
		for (int i = 0; i < nodes.size(); i++) {
			nodes.get(i).setPosition(20 + i % 4 * 600, 20 + i / 4 * 200);
		}
		nodes.get(1).setPosition(nodes.get(0).getPosition().x, nodes.get(0).getPosition().y);
		show(mfrag);
		on(() -> {
			for (int i = 0; i < nodes.size(); i++) {
				if (i != 1) {
					assertEquals(nodes.get(i).getName(), new Point((int) nodes.get(i).getPosition().x,
							(int) nodes.get(i).getPosition().y), shape(nodes.get(i)).getLocation());
				}
			}
			assertFalse(NodeSpread.areClose(shape(nodes.get(0)).getBody(), shape(nodes.get(1)).getBody()));
		});
	}

	/** The fill is the user's, all text is readable on it, and the line still says the kind. */
	@Test
	public void aNodeKeepsAColourOfItsOwn() throws Exception {
		MFrag mfrag = mfrag("DangerToSelf_MFrag");
		show(mfrag);
		Node resident = mfrag.getResidentNodeList().get(0), input = mfrag.getInputNodeList().get(0);
		on(() -> {
			CanvasPalette palette = CanvasPalette.current();
			for (Node node : mfrag.getNodes()) {
				assertNull(node.getName() + " has the usual colour of the classic editor", NodeLook.ownColour(Part.of(node), node));
			}
			for (Node node : new Node[] {resident, input}) {
				for (Color own : new Color[] {new Color(0x102060), new Color(0xFFD0D0)}) {
					node.setColor(own);
					assertEquals(own, NodeLook.ownColour(Part.of(node), node));
					java.util.Set<Integer> colours = coloursOf(shape(node));
					assertTrue(colours.contains(own.getRGB()));
					assertTrue(colours.contains(palette.textOn(own).getRGB()));
					assertFalse(colours.contains(NodeLook.fill(Part.of(node), palette).getRGB()));
					assertTrue(CanvasPalette.contrast(palette.textOn(own), own) >= 4.5);
				}
			}
		});
	}

	private static java.util.Set<Integer> coloursOf(Component shape) {
		BufferedImage image = new BufferedImage(shape.getWidth(), shape.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		shape.paint(g);
		g.dispose();
		java.util.Set<Integer> colours = new java.util.HashSet<>();
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				colours.add(image.getRGB(x, y));
			}
		}
		return colours;
	}

	@Test
	public void theStatusLineSaysOnceThatNodesMoved() throws Exception {
		String said = new Words(Locale.ENGLISH).get("nodesMovedApart");
		StatusLine status = (StatusLine) find(editor, "statusLine");
		show(mfrag("SensorReport_MFrag"));
		on(() -> assertEquals(said, status.getText()));
		on(() -> status.setText("something else"));
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> status.setText("something else"));
		show(mfrag("SensorReport_MFrag"));
		on(() -> assertEquals("something else", status.getText()));
	}

	@Test
	public void aFileGetsThePlacesOnTheCanvas() throws Exception {
		File file = new File(folder.getRoot(), "saved.ubf");
		MEBNEditorWindow[] window = new MEBNEditorWindow[1];
		on(() -> {
			window[0] = new MEBNEditorWindow(model);
			show(window[0].getEditor());
		});
		MFrag mfrag = mfrag("SensorReport_MFrag");
		show(mfrag);
		List<String> before = places();
		List<Rectangle> seen = new ArrayList<>();
		on(() -> {
			assertFalse(window[0].hasUnsavedChanges());
			for (Node node : mfrag.getNodes()) {
				seen.add(shape(node).getBounds());
			}
			// a save that fails leaves the model as it was
			try {
				window[0].getIO().save(new File(folder.getRoot(), "no/such/folder/saved.ubf"), model);
				throw new AssertionError("it was saved");
			} catch (IOException expected) {
				assertEquals(before, places());
			}
			window[0].getIO().save(file, model);
			assertFalse("the model has them now", before.equals(places()));
			assertFalse(window[0].hasUnsavedChanges());
		});
		MultiEntityBayesianNetwork saved = new UbfIO().loadMebn(file);
		for (MFrag one : saved.getDomainMFragList()) {
			if (one.getName().equals(mfrag.getName())) {
				for (Node node : one.getNodes()) {
					boolean found = false;
					for (Rectangle place : seen) {
						found |= place.x == (int) node.getPosition().x && place.y == (int) node.getPosition().y;
					}
					assertTrue(node.getName(), found);
				}
			}
		}
		on(() -> window[0].dispose());
	}

	@Test
	public void aNodeDroppedOnAnotherGoesBesideIt() throws Exception {
		MFrag mfrag = mfrag("DangerToSelf_MFrag");
		show(mfrag);
		Node dropped = mfrag.getResidentNodeList().get(0), under = mfrag.getInputNodeList().get(0);
		on(() -> {
			Rectangle stays = shape(under).getBounds();
			MFragNodeShape shape = shape(dropped);
			mouse(shape, MouseEvent.MOUSE_PRESSED);
			shape.setLocation(stays.x + 5, stays.y + 5);
			mouse(shape, MouseEvent.MOUSE_RELEASED);
			assertEquals(stays, shape(under).getBounds());
			assertEquals("the model has the place beside it", shape.getX(), dropped.getPosition().x, 0);
		});
		on(() -> assertEquals("and that of the others", 0, assertSpread("dropped", mfrag)));
	}

	private static void mouse(Component on, int id) {
		on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(), 0, 20, 20, 1, false, MouseEvent.BUTTON1));
	}

	@Test
	public void aligningNodesPutsNoneOnAnother() throws Exception {
		MFrag mfrag = mfrag("SensorReport_MFrag");
		show(mfrag);
		on(() -> {
			for (Node node : mfrag.getInputNodeList()) {
				shape(node).setState(UShape.STATE_SELECTED, null);
			}
			editor.getCanvas().onAlignNodes(UCanvas.NODE_ALIGN_LEFT);
		});
		on(() -> assertEquals(0, assertSpread("aligned", mfrag)));
	}

	/** A node that grows makes room for itself. */
	@Test
	public void aLongerNameCoversNoOtherNode() throws Exception {
		MFrag mfrag = mfrag("DangerToSelf_MFrag");
		show(mfrag);
		on(() -> {
			mfrag.getOrdinaryVariableList().get(0).setName("aVariableWithAMuchLongerNameThanBefore");
			editor.getCanvas().update();
			assertSpread("renamed", mfrag);
		});
	}

	@Test
	public void aNodeIsLargeEnoughForItsNameUpToALimit() throws Exception {
		ResidentNode node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> {
			assertNull("nothing is cut", shape(node).getToolTipText());
			int height = shape(node).getHeight();
			node.setName("AVeryLongNameForANodeThatSaysAllThereIsToSayAboutTheDangerToSelfAndMoreThanTwoLinesCanEverShowOfIt");
			shape(node).update();
			assertEquals(NodeNameFit.MAX_WIDTH, shape(node).getWidth(), 20);
			assertTrue("a second line", shape(node).getHeight() > height);
			assertTrue(shape(node).getToolTipText(), shape(node).getToolTipText().contains(node.getName()));
		});
	}

	@Test
	public void aResidentNodeSaysItsStates() throws Exception {
		Words words = new Words(Locale.ENGLISH);
		ResidentNode node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> {
			assertEquals(4, node.getPossibleValueLinkList().size());
			assertFalse("four states are all said", shape(node).getDetail().contains("more"));
			node.getPossibleValueLinkList().add(node.getPossibleValueLinkList().get(0));
			node.getPossibleValueLinkList().add(node.getPossibleValueLinkList().get(1));
			shape(node).update();
			assertTrue(shape(node).getDetail(), shape(node).getDetail().endsWith(words.get("moreStates", 2)));
			assertNotNull("the rest is in the tooltip", shape(node).getToolTipText());
			node.getPossibleValueLinkList().clear();
			shape(node).update();
			assertEquals(words.get("noStates"), shape(node).getDetail());
		});
	}

	/** Long state names take the room, never the count of the others. */
	@Test
	public void theCountOfStatesIsNeverCut() throws Exception {
		ResidentNode node = mfrag("Starship_MFrag").getResidentNodeList().get(0);
		for (ResidentNode one : mfrag("Starship_MFrag").getResidentNodeList()) {
			node = one.getPossibleValueLinkList().size() > node.getPossibleValueLinkList().size() ? one : node;
		}
		ResidentNode most = node;
		show(mfrag("Starship_MFrag"));
		on(() -> {
			assertTrue(most.getPossibleValueLinkList().size() > MFragNodeShape.STATES_NAMED);
			most.getPossibleValueLinkList().set(1, new StateLink(new CategoricalStateEntity("AStateWhoseNameTakesNearlyAllTheRoom") { }));
			shape(most).update();
			String detail = shape(most).getDetail();
			assertTrue(detail, detail.matches(".*\\+ \\d+ more"));
			most.getPossibleValueLinkList().set(0, new StateLink(new CategoricalStateEntity("AStateWhoseNameTakesMoreRoomThanAnyNodeOnTheCanvasEverHas") { }));
			shape(most).update();
			assertEquals(most.getPossibleValueLinkList().size() + " states", shape(most).getDetail());
		});
	}

	@Test
	public void aClickOnWhereAnInputIsFromOpensIt() throws Exception {
		MFrag mfrag = mfrag("DangerToSelf_MFrag");
		Node input = mfrag.getInputNodeList().get(0);
		ResidentNode home = MFragNodeShape.homeOf(input);
		show(mfrag);
		on(() -> {
			paint(editor);
			MFragNodeShape shape = shape(input);
			assertEquals("from " + home.getMFrag().getName(), shape.getDetail());
			Rectangle link = shape.getLink();
			click(shape, 3, 3);
			assertSame("a click beside it only selects", mfrag, editor.getController().getCurrentMFrag());
			click(shape, (int) link.getCenterX(), (int) link.getCenterY());
		});
		on(() -> {
			assertSame(home.getMFrag(), editor.getController().getCurrentMFrag());
			assertSame(home, editor.getController().getSelectedNode());
		});
	}

	private static void click(Component on, int x, int y) {
		for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
			on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
		}
	}

	/** The same without a mouse. */
	@Test
	public void theInspectorOpensWhereAnInputIsFrom() throws Exception {
		MFrag mfrag = mfrag("DangerToSelf_MFrag");
		Node input = mfrag.getInputNodeList().get(0);
		show(mfrag);
		on(() -> click(shape(input), shape(input).getWidth() / 2, 12));
		on(() -> ((JButton) find(editor, "openHome")).doClick());
		on(() -> assertSame(MFragNodeShape.homeOf(input), editor.getController().getSelectedNode()));
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child
					: child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** And the colour, which only the canvas shows. */
	@Test
	public void theMenuOfANodeHasWhatTheTreesMenuHas() throws Exception {
		Node node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> {
			shape(node).createBasicPopupMenu();
			List<String> items = new ArrayList<>();
			for (Component item : shape(node).popup.getComponents()) {
				if (item instanceof JMenuItem) {
					items.add(item.getName());
				}
			}
			assertEquals(Arrays.asList("menuRename", "menuColour", "menuDelete", null, null), items); // Core's two have no names
		});
	}

	/** In the Core 5.0 window the menu keeps this editor's entries, and Align and Distribute come after them (#2986). */
	@Test
	public void theNewWindowsMenuKeepsTheEditorsEntries() throws Throwable {
		Node node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		String style = System.setProperty("unbbayes.window", "new");
		try {
			on(() -> {
				shape(node).createPopupMenu();
				List<String> items = new ArrayList<>();
				for (Component item : shape(node).popup.getComponents()) {
					if (item instanceof JMenuItem) {
						items.add(item instanceof JMenu ? ((JMenu) item).getText() : item.getName());
					}
				}
				assertEquals(Arrays.asList("menuRename", "menuColour", "menuDelete", null, null, "Align", "Distribute"), items);
			});
		} finally {
			if (style == null) {
				System.clearProperty("unbbayes.window");
			} else {
				System.setProperty("unbbayes.window", style);
			}
		}
	}

	@Test
	public void eachKindHasAnOutlineOfItsOwn() {
		// a corner tells them apart: a trapezoid is wide above, a house is wide below, the others are round
		Shape input = NodeLook.outline(Part.INPUT, 0, 0, 160, 50), context = NodeLook.outline(Part.CONTEXT, 0, 0, 160, 50);
		Shape resident = NodeLook.outline(Part.RESIDENT, 0, 0, 160, 50), variable = NodeLook.outline(Part.VARIABLE, 0, 0, 160, 50);
		assertTrue(input.contains(3, 1));
		assertFalse(input.contains(3, 48));
		assertFalse(context.contains(3, 1));
		assertTrue(context.contains(3, 48));
		assertFalse(resident.contains(1, 1));
		assertTrue("a corner", resident.contains(4, 8));
		assertFalse("half a circle", variable.contains(4, 8));
	}

	/** An arc ends where the drawn line is, not at the rectangle around it. */
	@Test
	public void anArcEndsAtTheOutline() throws Exception {
		Node input = mfrag("DangerToSelf_MFrag").getInputNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> {
			MFragNodeShape shape = shape(input);
			assertTrue(shape.contain(shape.getCenterX(), shape.getCenterY()));
			assertFalse("beside the trapezoid's foot",
					shape.contain(shape.getGlobalX() + 7, shape.getGlobalY() + shape.getHeight() - 8));
		});
	}

	@Test
	public void aScreenReaderHearsTheKindTheNameAndTheStates() throws Exception {
		Node node = mfrag("DangerToSelf_MFrag").getResidentNodeList().get(0);
		show(mfrag("DangerToSelf_MFrag"));
		on(() -> {
			String said = shape(node).getAccessibleContext().getAccessibleName();
			assertTrue(said, said.startsWith("Resident node DangerToSelf(s, t), "));
		});
	}

	/** The keyboard's user must reach every node, in the MFrags of a real model. */
	@Test
	public void theArrowKeysReachEveryNode() throws Exception {
		model.startTrackingChanges();
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag.getNodes().isEmpty()) {
				continue;
			}
			show(mfrag);
			on(() -> {
				arrow(KeyEvent.VK_DOWN); // from nothing to the first node
				Set<Node> reached = Collections.newSetFromMap(new IdentityHashMap<>());
				Deque<Node> open = new ArrayDeque<>(editor.getController().getSelectedNodes());
				assertEquals(1, open.size());
				while (!open.isEmpty()) {
					Node node = open.remove();
					if (reached.add(node)) {
						for (int key : new int[] {KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN}) {
							editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
							editor.getController().unselectAll();
							editor.getController().selectNode(node);
							arrow(key);
							assertEquals(1, editor.getController().getSelectedNodes().size());
							open.add(editor.getController().getSelectedNode());
						}
					}
				}
				assertEquals(mfrag.getName(), mfrag.getNodes().size(), reached.size());
			});
		}
		assertFalse("looking changes nothing", model.hasUnsavedChanges());
	}

	private void arrow(int key) {
		Object action = editor.getCanvas().getInputMap().get(KeyStroke.getKeyStroke(key, 0));
		editor.getCanvas().getActionMap().get(action).actionPerformed(null);
	}
}
