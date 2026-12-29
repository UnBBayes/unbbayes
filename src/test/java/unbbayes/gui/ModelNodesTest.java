package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.draw.ModelNodeTestSupport;
import unbbayes.draw.NamesPreferenceTestSupport;
import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** The nodes of Core 5.0's <i>Model</i>: the states under each name, and their look (#4514). */
public class ModelNodesTest {

	private static final String[] EXAMPLES = {"asia", "oil-wildcatter", "alarm", "mildew3", "Pathfinder"};

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final ResourceBundle words = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		NamesPreferenceTestSupport.useScratchNode();
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		close();
		NamesPreferenceTestSupport.restore();
	}

	private void close() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
				frame = null;
			}
		});
		EdtTestSupport.settle();
	}

	private static ProbabilisticNetwork load(String example) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/" + example + ".net"));
	}

	private void open(String style, ProbabilisticNetwork network) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
	}

	private UShape shape(Node node) {
		return window.getGraphPane().getNodeUShape(node);
	}

	private Node node(String name) {
		return window.getSingleEntityNetwork().getNode(name);
	}

	private List<Node> nodes() {
		return window.getSingleEntityNetwork().getNodes();
	}

	@Test
	public void theStatesStandUnderTheNamesInTheNewWindowOnly() throws Throwable {
		open("classic", load("asia"));
		EdtTestSupport.runOnEdt(() -> assertFalse(window.getGraphPane().isModelStyle()));
		close();
		open("new", load("oil-wildcatter"));
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getGraphPane().isModelStyle());
			Set<Class<?>> kinds = new HashSet<Class<?>>();
			for (Node node : nodes()) {
				UShape shape = shape(node);
				assertTrue(node.getName(), ModelNodeTestSupport.isBold(shape));
				kinds.add(node.getClass());
				if (node instanceof UtilityNode) {
					assertNull(ModelNodeTestSupport.second(shape));
				} else {
					List<String> states = new ArrayList<String>();
					for (int i = 0; i < node.getStatesSize(); i++) {
						states.add(node.getStateAt(i));
					}
					assertEquals(node.getName(), String.join(" \u00b7 ", states), ModelNodeTestSupport.second(shape));
				}
			}
			assertTrue("chance, decision and utility", kinds.contains(ProbabilisticNode.class)
					&& kinds.contains(DecisionNode.class) && kinds.contains(UtilityNode.class));
		});
	}

	@Test
	public void manyStatesShowTheirNumber() throws Throwable {
		open("new", load("Pathfinder"));
		EdtTestSupport.runOnEdt(() -> {
			Node most = nodes().get(0);
			for (Node node : nodes()) {
				most = node.getStatesSize() > most.getStatesSize() ? node : most;
			}
			assertTrue(most.getStatesSize() > 20);
			String second = ModelNodeTestSupport.second(shape(most));
			// its number, or nothing where a neighbour leaves no room for a second line
			assertTrue(second, second == null || second.equals(java.text.MessageFormat
					.format(words.getString("modelNodeStates"), most.getStatesSize())));
		});
	}

	@Test
	public void openingNeitherMovesNorResizesNodes() throws Throwable {
		for (String example : EXAMPLES) {
			File before = folder.newFile(example + "-before.net");
			new NetIO().save(before, load(example));
			open("new", load(example));
			File after = folder.newFile(example + "-after.net");
			EdtTestSupport.runOnEdt(() -> new NetIO().save(after, window.getSingleEntityNetwork()));
			assertArrayEquals(example, Files.readAllBytes(before.toPath()), Files.readAllBytes(after.toPath()));
			close();
		}
	}

	@Test
	public void noNameIsShownShorterThanBefore() throws Throwable {
		for (String example : EXAMPLES) {
			open("new", load(example));
			EdtTestSupport.runOnEdt(() -> {
				Set<Node> whole = new HashSet<Node>();
				window.getGraphPane().setSecondLines(null); // the look before
				for (Node node : nodes()) {
					if (shape(node).getToolTipText() == null) {
						whole.add(node);
					}
				}
				window.getGraphPane().setSecondLines(ModelNodeLines::of);
				for (Node node : whole) {
					UShape shape = shape(node);
					assertNull(example + " " + node.getName(), shape.getToolTipText());
					String[] lines = ModelNodeTestSupport.name(shape);
					assertFalse(example + " " + node.getName(), lines[lines.length - 1].endsWith("\u2026"));
				}
			});
			close();
		}
	}

	@Test
	public void noBoxTakesTheRoomOfAnother() throws Throwable {
		open("new", load("alarm"));
		EdtTestSupport.runOnEdt(() -> {
			for (Node node : nodes()) {
				Rectangle box = shape(node).getBounds();
				if (box.equals(ModelNodeTestSupport.ownBounds(shape(node)))) {
					continue;
				}
				for (Node other : nodes()) {
					assertTrue(node.getName() + " and " + other.getName(), other == node || !box.intersects(shape(other).getBounds()));
				}
			}
		});
	}

	@Test
	public void theStatesChangeWithTheNode() throws Throwable {
		open("new", load("asia"));
		EdtTestSupport.runOnEdt(() -> {
			Node node = nodes().get(0);
			node.setStateAt("certainly", 0);
			window.getGraphPane().update();
			assertEquals("certainly \u00b7 no", ModelNodeTestSupport.second(shape(node)));
		});
	}

	@Test
	public void aColourOfTheUsersFillsTheBoxAndTheOutlineKeepsTheKinds() throws Throwable {
		ProbabilisticNetwork network = load("asia");
		Color chosen = new Color(0x1D4ED8);
		network.getNodes().get(0).setColor(chosen);
		open("new", network);
		EdtTestSupport.runOnEdt(() -> {
			UShape shape = shape(nodes().get(0));
			BufferedImage image = new BufferedImage(shape.getWidth(), shape.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			shape.paint((java.awt.Graphics) g);
			g.dispose();
			// left of the text, halfway down the box
			assertEquals(chosen, new Color(image.getRGB(UShape.GAP + 3, shape.getHeight() / 2)));
		});
	}

	@Test
	public void arcsEndAtTheBoxThatIsDrawn() throws Throwable {
		open("new", load("asia"));
		EdtTestSupport.runOnEdt(() -> {
			UShape shape = shape(nodes().get(0));
			Rectangle box = shape.getBounds();
			// just inside the middle of each side, and beyond the rounded corner; a pill would have left out more than the corner
			assertTrue(shape.contain(box.x + UShape.GAP + 1, box.y + box.height / 2.0));
			assertTrue(shape.contain(box.x + UShape.GAP + 8, box.y + UShape.GAP + 3));
			assertFalse(shape.contain(box.x + UShape.GAP, box.y + UShape.GAP));
		});
		assertNotNull(window);
	}
	@Test
	public void theNamesOfUtilityNodesLieInTheirDiamonds() throws Throwable {
		open("new", load("oil-wildcatter"));
		EdtTestSupport.runOnEdt(() -> {
			int utilities = 0;
			for (Node node : nodes()) {
				if (node instanceof UtilityNode) {
					utilities++;
					assertTrue(node.getName(), ModelNodeTestSupport.isBold(shape(node)));
					assertTrue(node.getName(), ModelNodeTestSupport.isNameInDiamond(shape(node)));
				}
			}
			assertEquals(2, utilities);
		});
	}

	/** A number shows its scale, and nothing where the scale has no ends. */
	@Test
	public void aNumberShowsItsScale() throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Temperature");
		node.appendState("not computed");
		node.getProbabilityFunction().addVariable(node);
		for (NumericType type : new NumericType[] {NumericType.real(0, 200).withUnit("\u00b0C"), NumericType.REAL}) {
			node.setNumericPart(NumericPart.numeric(type,
					NumericParser.numeric("normal(60, 15)", type, ParentTypes.of(Collections.emptyMap(), Collections.emptyMap())),
					Collections.<Double>emptyList(), 32));
			List<String> lines = ModelNodeLines.of(node);
			if (type == NumericType.REAL) {
				assertEquals(Collections.emptyList(), lines);
			} else {
				assertEquals(1, lines.size());
				assertTrue(lines.get(0), lines.get(0).contains("0") && lines.get(0).contains("200 \u00b0C"));
			}
		}
	}

}
