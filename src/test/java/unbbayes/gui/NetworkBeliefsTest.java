package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;
import java.awt.BorderLayout;
import javax.swing.ListModel;
import com.formdev.flatlaf.util.UIScale;
import org.junit.rules.TemporaryFolder;
import org.junit.Rule;
import javax.swing.JOptionPane;
import javax.swing.JFileChooser;
import java.util.stream.IntStream;
import java.nio.file.StandardCopyOption;
import java.nio.file.Files;
import java.awt.KeyboardFocusManager;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import java.util.ResourceBundle;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Container;
import java.awt.Graphics2D;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.ChoiceRows;
import unbbayes.controller.NetworkController;
import javax.swing.JTable;
import java.awt.event.KeyListener;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.text.MessageFormat;
import java.lang.reflect.Field;
import java.util.ResourceBundle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;
import java.util.function.Function;
import java.util.prefs.Preferences;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.LookAndFeel;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.NamesPreference;
import unbbayes.gui.resources.GuiResources;
import unbbayes.util.ResourceController;
import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.MainController;
import unbbayes.controller.Observation;
import unbbayes.draw.CanvasZoom;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.StatusNotice;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.prs.INode;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TableTooLargeException;
import unbbayes.prs.bn.TreeVariable;

/**
 * The cards of <i>Beliefs</i> in the network window of Core 5.0 (#2989, part 3). Some of these tests expect the English words and
 * the decimal point: run the class in English. It isn't set here, as the pictures are also taken in Portuguese.
 */
public class NetworkBeliefsTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static final String ASIA = "examples/bn/net/asia.net";

	/**
	 * The program's window. The next test with the same style and look gets it too, with a network window of its own: opening the program for each
	 * test took more than a third of this class's time (#4583).
	 */
	private static UnBBayesFrame frame;
	private static String frameKind;
	private static Dimension frameSize;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;
	private Preferences scratch;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
		scratch = Preferences.userRoot().node("unbbayes-tests/beliefs-" + System.nanoTime());
		EvidenceTreeOrder.usePreferencesForTests(scratch); // the order of the list is the user's choice
	}

	@After
	public void tearDown() throws Throwable {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		EvidenceTreeOrder.usePreferencesForTests(null);
		scratch.removeNode();
		if (styleBefore == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, styleBefore);
		}
		EdtTestSupport.runOnEdt(() -> {
			MenuSelectionManager.defaultManager().clearSelectedPath();
			if (frame != null) {
				for (Window each : frame.getOwnedWindows()) {
					each.dispose();
				}
				for (JInternalFrame each : frame.getDesktop().getAllFrames()) {
					each.dispose();
				}
			}
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	@AfterClass
	public static void closeProgram() throws Throwable {
		if (frame != null) {
			EdtTestSupport.runOnEdt(() -> frame.dispose());
			frame = null;
			EdtTestSupport.settle();
		}
	}

	private void open(String style, FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		String kind = style + " " + look.getName();
		if (!kind.equals(frameKind)) {
			closeProgram();
			frameKind = kind;
		}
		System.setProperty(WindowStyle.PROPERTY, style);
		boolean[] atDisplay = new boolean[1];
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			atDisplay[0] = frame == null || !frame.getSize().equals(frameSize);
			if (frame == null) {
				frame = new MainController().getScreen();
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				frameSize = frame.getSize();
			}
			frame.setSize(frameSize);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		if (atDisplay[0]) {
			EdtTestSupport.settle();
			EdtTestSupport.settle();
		} else {
			runQueued();
		}
	}

	/** {@link EdtTestSupport#settle()} without its 20 ms for the display: for what stays inside a window that is open already. */
	private static void runQueued() throws Throwable {
		EdtTestSupport.runOnEdt(EdtTestSupport::settle);
	}

	private void open(ProbabilisticNetwork network) throws Throwable {
		open("new", new FlatLightLaf(), network);
	}

	private static ProbabilisticNetwork load(String file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(new File(file));
	}

	/** With the button, on its own thread, as the user does. */
	private void seeBeliefs() throws Throwable {
		EdtTestSupport.runOnEdt(() -> named(window, "seeBeliefs").doClick(0));
		await(() -> window.isCompiled() && !window.isCompiling());
	}

	private interface Question {
		boolean ask() throws Exception;
	}

	private void await(Question question) throws Throwable {
		long deadline = System.currentTimeMillis() + 60000;
		boolean[] yes = new boolean[1];
		EdtTestSupport.runOnEdt(() -> yes[0] = question.ask());
		while (!yes[0]) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			Thread.sleep(2);
			EdtTestSupport.runOnEdt(() -> yes[0] = question.ask());
		}
		runQueued();
	}

	private static AbstractButton named(Container in, String name) {
		return (AbstractButton) find(in, name);
	}

	private static Component find(Container in, String name) {
		for (Component each : in.getComponents()) {
			Component found = name.equals(each.getName()) ? each : each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private NetworkBeliefs beliefs() {
		return window.getBeliefs();
	}

	private ProbabilisticNode node(String name) {
		return (ProbabilisticNode) window.getSingleEntityNetwork().getNode(name);
	}

	/** Presses and lets go at a row of a card, so many times, as fast as a double-click. */
	private void click(String node, int row, int times, int modifiers) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			Rectangle box = canvas.boxOf(window.getSingleEntityNetwork().getNode(node));
			Point2D place = canvas.toView(new Point2D.Double(box.x + 30,
					box.y + NodeStyle.HEADER_HEIGHT + (row + 0.5) * NodeStyle.STATE_ROW_HEIGHT));
			Point at = new Point((int) place.getX(), (int) place.getY());
			for (int count = 1; count <= times; count++) {
				for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
					canvas.dispatchEvent(new MouseEvent(canvas, id, System.currentTimeMillis(),
							modifiers | (id == MouseEvent.MOUSE_PRESSED ? InputEvent.BUTTON1_DOWN_MASK : 0), at.x, at.y, count, false,
							MouseEvent.BUTTON1));
				}
			}
		});
		await(() -> !beliefs().getUpdates().isRunning());
	}

	private void click(String node, int row) throws Throwable {
		click(node, row, 1, 0);
	}

	private Map<TreeVariable, Observation> observed() {
		return beliefs().getUpdates().getObservations();
	}

	private float belief(String node, int state) {
		return beliefs().getUpdates().getBeliefs(node(node))[state];
	}

	private byte[] saved(Graph network) throws Exception {
		File file = folder.newFile();
		new NetIO().save(file, network);
		return Files.readAllBytes(file.toPath());
	}

	private static Map<String, String> places(ProbabilisticNetwork network) {
		Map<String, String> places = new TreeMap<String, String>();
		for (Node node : network.getNodes()) {
			places.put(node.getName(), node.getPosition() + " " + node.getWidth() + "x" + node.getHeight());
		}
		return places;
	}

	// ---- the view

	@Test
	public void beliefsShowsCards() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertTrue(beliefs().isShowing());
			assertFalse("the tree has made room for the new list", window.getNetWindowCompilation().getCenterPanel().isShowing());
			for (Node node : window.getSingleEntityNetwork().getNodes()) {
				assertTrue(node.getName(), beliefs().getCanvas().shows(node));
			}
			assertNotNull(find(window.getNetWindowCompilation(), "beliefsHeader"));
			assertFalse("nothing to clear", named(window, "clearEvidence").isEnabled());
			assertTrue("what to do first", texts(beliefs().getList()).contains(GuiWords.of("evidenceNone")));
			assertEquals("equally likely: the first of the file", node("S").getStateAt(0) + "  " + window.getPercentText().format(0.5),
					beliefs().getMostLikelyText(node("S")));
			named(window, "beliefsToModel").doClick(0);
			assertFalse(window.isCompiled());
			assertFalse(beliefs().isOpen());
			assertTrue("the canvas of Model is there", window.getJspGraph().isShowing());
		});
	}

	/** Model can change the states of a node, and the cards that were closed must not read the numbers of before (#4703). */
	@Test
	public void aStateAddedInModelDoesNotBreakThePaintingOfTheCards() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			named(window, "beliefsToModel").doClick(0);
			window.getGraphPane().selectNode(node("S"));
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			window.getNetWindowEdition().getBtnAddState().doClick(0);
			assertEquals(3, node("S").getStatesSize());
			JComponent canvas = beliefs().getCanvas();
			BufferedImage image = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
			canvas.printAll(image.createGraphics());
		});
		runQueued();
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> assertNotNull(beliefs().getMostLikelyText(node("S"))));
	}

	@Test
	public void todaysWindowHasNoCards() throws Throwable {
		open("classic", new FlatLightLaf(), load(ASIA));
		EdtTestSupport.runOnEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick(0));
		await(() -> window.isCompiled() && !window.isCompiling());
		EdtTestSupport.runOnEdt(() -> {
			assertNull(window.getBeliefs());
			assertSame(window.getJspGraph(), window.getNetWindowCompilation().getCenterPanel().getRightComponent());
			assertTrue(window.getNetWindowCompilation().getJtbCompilation().isShowing());
		});
	}

	/** Decisions show their expected values, and no number ignores an open decision (#2993). */
	@Test
	public void aNetworkWithDecisionsShowsTheBestPlan() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/oil-wildcatter.net");
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertEquals("yes  22.5", beliefs().getMostLikelyText(network.getNode("Test")));
			assertEquals("depends", beliefs().getMostLikelyText(network.getNode("Drill")));
			assertEquals("", beliefs().getMostLikelyText(network.getNode("Cost")));
			assertTrue(beliefs().getMostLikelyText(network.getNode("Seismic")).startsWith("diffuse"));
			beliefs().choose(network.getNode("Test"));
			assertFalse("a decision has no probabilities", find(beliefs().getDetails(), "whatChanged").isShowing());
			assertEquals("Seismic test?, expected value. yes, best choice " + String.format("%.1f", 22.5) + ". no "
					+ String.format("%.1f", 20.0), beliefs().getCanvas().getAccessibleContext().getAccessibleDescription());
			window.setDecimals(2); // the decimals of the options are those of the expected values too
			assertEquals("yes  " + String.format("%.2f", 22.5), beliefs().getMostLikelyText(network.getNode("Test")));
			String heard = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.endsWith(". no " + String.format("%.2f", 20.0)));
			window.setDecimals(1);
			beliefs().choose(network.getNode("Cost"));
			beliefs().observe((TreeVariable) network.getNode("Test"), Observation.is(1));
		});
		EdtTestSupport.runOnEdt(() -> assertEquals("no  20.0", beliefs().getMostLikelyText(network.getNode("Test"))));
	}

		private String said(String name) {
		return ((WrappedText) find(beliefs().getDetails(), name)).getText();
	}

	private static String menuTexts(JPopupMenu menu) {
		return Arrays.stream(menu.getComponents()).filter(each -> each instanceof JMenuItem).map(each -> ((JMenuItem) each).getText())
				.collect(Collectors.joining(", "));
	}

	/** Which choices the numbers assume, in the tooltip, the panel and for a screen reader (#2993). */
	@Test
	public void aNodeAfterTwoDecisionsNamesBothChoices() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/car_buyer.net");
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			Node result = network.getNodes().stream().filter(node -> node.getName().equals("C6")).findFirst().get(); // R2: Test 2 result
			assertEquals("These numbers assume T1: Do test 1? = \u201ctransmission\u201d, and then the best choice in T2: Do test 2? for each result.",
					beliefs().getAssumedSentence(result));
		});
	}

	/** A decision that shows no number has no numbers that could assume a choice (#2993). */
	@Test
	public void aDecisionWithTooManyResultsAssumesNothing() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("many results");
		int results = 101;
		Node first = addNode(network, new DecisionNode(), "First", 2), seen = addNode(network, new ProbabilisticNode(), "Seen", results);
		Node second = addNode(network, new DecisionNode(), "Second", 2), utility = addNode(network, new UtilityNode(), "U", 0);
		for (Node[] arc : new Node[][] { { first, seen }, { first, second }, { seen, second }, { first, utility }, { second, utility } }) {
			network.addEdge(new Edge(arc[0], arc[1]));
		}
		PotentialTable chances = ((ProbabilisticNode) seen).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) {
			chances.setValue(i, 1f / results);
		}
		PotentialTable utilities = ((UtilityNode) utility).getProbabilityFunction();
		for (int i = 0; i < 4; i++) {
			utilities.setValue(i, 10 * (i + 1));
		}
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("These numbers assume the best choice: First = \u201cs1\u201d.", beliefs().getAssumedSentence(seen));
			assertNull(beliefs().getAssumedSentence(second));
		});
	}

	/** Two assumed choices are joined by <i>and</i>. The plan never assumes more: it looks two decisions ahead (#2993). */
	@Test
	public void theSentenceListsTwoAssumedChoices() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two decisions");
		Node a = addNode(network, new DecisionNode(), "A", 2), b = addNode(network, new DecisionNode(), "B", 2);
		Node seen = addNode(network, new ProbabilisticNode(), "Seen", 2), utility = addNode(network, new UtilityNode(), "U", 0);
		for (Node[] arc : new Node[][] { { a, b }, { a, seen }, { b, seen }, { a, utility }, { b, utility } }) {
			network.addEdge(new Edge(arc[0], arc[1]));
		}
		PotentialTable chances = ((ProbabilisticNode) seen).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) { // it differs with each choice, or there would be nothing to assume
			chances.setValue(i, i % 2 == 0 ? (i / 2 + 1) / 10f : 1 - (i / 2 + 1) / 10f);
		}
		PotentialTable utilities = ((UtilityNode) utility).getProbabilityFunction();
		for (int i = 0; i < utilities.tableSize(); i++) {
			utilities.setValue(i, 10 * i); // the last option of each is the best
		}
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> assertEquals("These numbers assume the best choices: A = \u201cs1\u201d and B = \u201cs1\u201d.",
				beliefs().getAssumedSentence(seen)));
	}

	/**
	 * With evidence below an open decision, its options show <i>?</i>, and the card says why and what to do, as today's window
	 * does (#2993, #3528).
	 */
	@Test
	public void optionsWithoutAValueSayWhy() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("orders");
		Node order = addNode(network, new ProbabilisticNode(), "Order", 2), first = addNode(network, new DecisionNode(), "First", 2);
		Node second = addNode(network, new DecisionNode(), "Second", 2), review = addNode(network, new ProbabilisticNode(), "Review", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0), other = addNode(network, new UtilityNode(), "V", 0);
		for (Node[] arc : new Node[][] { { first, second }, { order, second }, { order, review }, { second, review }, { order, utility },
				{ second, utility }, { first, other } }) {
			network.addEdge(new Edge(arc[0], arc[1]));
		}
		fill(order, .5f, .5f);
		fill(review, .9f, .1f, .01f, .99f, .9f, .1f, .8f, .2f);
		fill(utility, 60, 0, 50, 40);
		fill(other, 0, -5);
		open(network);
		seeBeliefs();
		String reason = "No expected values for First yet. Decide Second, add evidence on Order, or remove the evidence on Review.";
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) review, Observation.is(0)));
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(first);
			assertEquals(reason, beliefs().getAssumedSentence(first));
			String heard = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.startsWith("First") && heard.contains("s0, ?") && heard.contains("s1, ?"));
			assertEquals("no number assumes anything", "", said("decisionAssumes"));
			assertEquals("", beliefs().getMostLikelyText(first));
			// no card says to decide something whose own card sends the user back
			assertEquals("the decision that the sentence names says the same", reason, beliefs().getAssumedSentence(second));
			beliefs().choose(second);
			String named = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(named, named.startsWith("Second. s0, ?"));
			beliefs().choose(order);
			String waits = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(waits, waits.startsWith("Order, Decide Second first"));
			beliefs().observe((TreeVariable) first, Observation.is(0)); // deciding it doesn't give it a number
		});
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(reason, beliefs().getAssumedSentence(first));
			assertEquals("", beliefs().getMostLikelyText(first));
			beliefs().choose(first);
			String made = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(made, made.startsWith("First. s0, ?. s1, \u2013"));
			beliefs().observe((TreeVariable) second, Observation.is(0)); // what the sentence asks for
		});
		EdtTestSupport.runOnEdt(() -> {
			assertNull(beliefs().getAssumedSentence(first));
			assertEquals("s0  " + String.format("%.1f", 59.3), beliefs().getMostLikelyText(first));
		});
	}

	/** An option that the evidence rules out has nothing to say while the decision has no values: it shows <i>?</i> (#2993). */
	@Test
	public void aRuledOutOptionWaitsWithTheOthers() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("ruled out");
		Node order = addNode(network, new ProbabilisticNode(), "Order", 2), first = addNode(network, new DecisionNode(), "First", 2);
		Node second = addNode(network, new DecisionNode(), "Second", 2), seen = addNode(network, new ProbabilisticNode(), "Seen", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0);
		for (Node[] arc : new Node[][] { { first, second }, { order, second }, { second, seen }, { order, utility }, { second, utility } }) {
			network.addEdge(new Edge(arc[0], arc[1]));
		}
		fill(order, .5f, .5f);
		fill(seen, 1, 0, 0, 1); // only the second option of Second can give the second result
		fill(utility, 60, 0, 50, 40);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) seen, Observation.is(1)));
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(second);
			String heard = beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.startsWith("Second. s0, ?. s1, ?"));
		});
	}

	/** Two decisions without an order are taken in one by the program, and each says what its numbers assume (#2993). */
	@Test
	public void unorderedDecisionsSayWhatTheyAssume() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("unordered");
		Node a = addNode(network, new DecisionNode(), "A", 2), b = addNode(network, new DecisionNode(), "B", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0);
		network.addEdge(new Edge(a, utility));
		network.addEdge(new Edge(b, utility));
		fill(utility, 0, 10, 20, 50);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			Node earlier = DecisionOrder.of(network.getNodes()).getDecisions().get(0);
			Node later = earlier == a ? b : a;
			beliefs().choose(earlier);
			assertEquals("These numbers assume the best choice in " + later.getName() + " afterwards.", said("decisionAssumes").split("\n")[0]);
			assertEquals("These numbers assume the best choice: " + earlier.getName() + " = \u201cs1\u201d.",
					beliefs().getAssumedSentence(later));
		});
	}

	private String heard(Node node) {
		beliefs().choose(node);
		return beliefs().getCanvas().getAccessibleContext().getAccessibleDescription();
	}

	/** While the plan is calculated, nothing asks the user to decide anything, and nothing has a number that may be wrong (#2993). */
	@Test
	public void noCardSaysWhatToDoWhileThePlanIsOnItsWay() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("on its way");
		Node first = addNode(network, new DecisionNode(), "First", 2), after = addNode(network, new ProbabilisticNode(), "After", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0);
		network.addEdge(new Edge(first, after));
		network.addEdge(new Edge(after, utility));
		fill(after, .5f, .5f, .2f, .8f);
		fill(utility, 10, 0);
		open(network);
		seeBeliefs();
		CountDownLatch release = new CountDownLatch(1);
		EdtTestSupport.runOnEdt(() -> {
			beliefs().beforePlan = () -> {
				try {
					release.await(30, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			};
			beliefs().open(false); // as if it opened for the first time
			String waiting = heard(after);
			release.countDown();
			assertTrue(waiting, waiting.startsWith("After"));
			assertFalse(waiting, waiting.contains("Decide") || waiting.contains("%"));
		});
		long end = System.currentTimeMillis() + 10000;
		while (window.isCompiling() && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		EdtTestSupport.runOnEdt(() -> assertTrue(heard(after), heard(after).startsWith("After, after the best choice. ")));
	}

	/** Where the plan runs out of memory, the beliefs stay, and the nodes after the decision say what to do (#2993). */
	@Test
	public void aPlanThatFailsKeepsTheBeliefs() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("no plan");
		Node before = addNode(network, new ProbabilisticNode(), "Before", 2), first = addNode(network, new DecisionNode(), "First", 2);
		Node after = addNode(network, new ProbabilisticNode(), "After", 2), utility = addNode(network, new UtilityNode(), "U", 0);
		Node second = addNode(network, new DecisionNode(), "Second", 2);
		network.addEdge(new Edge(first, after));
		network.addEdge(new Edge(first, second));
		network.addEdge(new Edge(after, utility));
		network.addEdge(new Edge(second, utility));
		fill(before, .3f, .7f);
		fill(after, .5f, .5f, .2f, .8f);
		fill(utility, 10, 0, 5, 2);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) first, Observation.is(0)));
		EdtTestSupport.runOnEdt(() -> {
			beliefs().beforePlan = () -> {
				throw new OutOfMemoryError("as a large diagram can");
			};
			beliefs().open(false);
		});
		long end = System.currentTimeMillis() + 10000;
		while (window.isCompiling() && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().getMostLikelyText(before), beliefs().getMostLikelyText(before).startsWith("s1"));
			assertEquals("", beliefs().getMostLikelyText(first)); // made, and its number can't be trusted without the plan
			assertTrue(heard(first), heard(first).contains("Decide Second first"));
		});
	}

	/** After an update that failed, the cards go on saying what to do, also when they are drawn again (#2993). */
	@Test
	public void afterAFailedUpdateTheCardsStillSayWhatToDo() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("failed");
		Node first = addNode(network, new DecisionNode(), "First", 2), after = addNode(network, new ProbabilisticNode(), "After", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0);
		network.addEdge(new Edge(first, after));
		network.addEdge(new Edge(after, utility));
		fill(after, .5f, .5f, .2f, .8f);
		fill(utility, 10, 0);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> { });
			beliefs().beforePlan = () -> {
				throw new InternalError("an error that the plan doesn't expect");
			};
			beliefs().open(false);
		});
		long end = System.currentTimeMillis() + 10000;
		while (window.isCompiling() && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(heard(after), heard(after).contains("Decide First first"));
			beliefs().beliefsChanged(); // as after anything that doesn't run an update
			assertTrue(heard(after), heard(after).contains("Decide First first"));
		});
	}

	/** Without a plan, the sentences name the decision that is made first, wherever it stands in the file (#2993). */
	@Test
	public void withoutAPlanTheCardsNameTheFirstDecision() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("later one first");
		Node second = addNode(network, new DecisionNode(), "Second", 2), first = addNode(network, new DecisionNode(), "First", 2);
		Node after = addNode(network, new ProbabilisticNode(), "After", 2), utility = addNode(network, new UtilityNode(), "U", 0);
		network.addEdge(new Edge(first, second));
		network.addEdge(new Edge(second, after));
		network.addEdge(new Edge(after, utility));
		fill(after, .5f, .5f, .2f, .8f);
		fill(utility, 10, 0);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().beforePlan = () -> {
				throw new OutOfMemoryError("as a large diagram can");
			};
			beliefs().open(false);
		});
		long end = System.currentTimeMillis() + 10000;
		while (window.isCompiling() && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(heard(after), heard(after).contains("Decide First first"));
			assertTrue(heard(second), heard(second).contains("Decide First first"));
		});
	}

	/** Sets the values of the node's table, which gets the node's parents from the arcs. */
	private static void fill(Node node, float... values) {
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static Node addNode(ProbabilisticNetwork network, Node node, String name, int states) {
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable((ProbabilisticNode) node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable((UtilityNode) node);
		}
		network.addNode(node);
		return node;
	}

	/** Without a plan, a decision with one of two options ruled out is made, and the ruled-out one isn't shown as chosen. */
	@Test
	public void anOptionThatIsRuledOutIsNotTheChosenOne() throws Throwable {
		Node[] nodes = openWithoutPlan(2);
		EdtTestSupport.runOnEdt(() -> {
			java.lang.reflect.Field field = NetworkBeliefs.class.getDeclaredField("shown");
			field.setAccessible(true);
			List<ChoiceRows.Row> rows = ((NodeBeliefs) field.get(beliefs())).getChoices(nodes[0]);
			assertEquals(Arrays.asList("\u2013", null), rows.stream().map(ChoiceRows.Row::getChoice).collect(Collectors.toList()));
			assertTrue("none is chosen", rows.stream().noneMatch(ChoiceRows.Row::isBest));
		});
	}

	/** Ruling out one of three options leaves the decision open: without a plan, what follows it still has no numbers. */
	@Test
	public void rulingOutAnOptionDoesNotMakeTheDecision() throws Throwable {
		Node[] nodes = openWithoutPlan(3);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(heard(nodes[1]), heard(nodes[1]).contains("Decide First first"));
			assertFalse(heard(nodes[1]), heard(nodes[1]).contains("%"));
		});
	}

	/** First, then After and a utility. The first option of First is ruled out, and the plan fails as Beliefs opens. */
	private Node[] openWithoutPlan(int options) throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("no plan");
		Node first = addNode(network, new DecisionNode(), "First", options), after = addNode(network, new ProbabilisticNode(), "After", 2);
		Node utility = addNode(network, new UtilityNode(), "U", 0);
		network.addEdge(new Edge(first, after));
		network.addEdge(new Edge(after, utility));
		PotentialTable chances = ((ProbabilisticNode) after).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) {
			chances.setValue(i, 0.5f);
		}
		fill(utility, 10, 0);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) first, Observation.isNot(0)));
		EdtTestSupport.runOnEdt(() -> {
			beliefs().beforePlan = () -> {
				throw new OutOfMemoryError("as a large diagram can");
			};
			beliefs().open(false);
		});
		long end = System.currentTimeMillis() + 10000;
		while (window.isCompiling() && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		return new Node[] { first, after };
	}

	/** A decision with one of three options ruled out is still to be made, and the panel says that its numbers assume a choice. */
	@Test
	public void rulingOutAnOptionKeepsWhatThePanelAssumes() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("two decisions");
		Node first = addNode(network, new DecisionNode(), "First", 2), second = addNode(network, new DecisionNode(), "Second", 3);
		Node seen = addNode(network, new ProbabilisticNode(), "Seen", 2), utility = addNode(network, new UtilityNode(), "U", 0);
		for (Node[] arc : new Node[][] { { first, second }, { second, seen }, { first, utility }, { second, utility } }) {
			network.addEdge(new Edge(arc[0], arc[1]));
		}
		PotentialTable chances = ((ProbabilisticNode) seen).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) {
			chances.setValue(i, i % 2 == 0 ? (i / 2 + 1) / 10f : 1 - (i / 2 + 1) / 10f);
		}
		PotentialTable utilities = ((UtilityNode) utility).getProbabilityFunction();
		for (int i = 0; i < utilities.tableSize(); i++) {
			utilities.setValue(i, i);
		}
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) second, Observation.isNot(0)));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(first);
			assertTrue(said("decisionAssumes"), said("decisionAssumes").contains("Second"));
			beliefs().choose(second);
			assertTrue(said("decisionAssumes"), said("decisionAssumes").contains(GuiWords.of("decisionNodesAfter")));
			beliefs().observe((TreeVariable) second, Observation.is(1));
		});
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> { // the choice is taken back, and the numbers go on counting it until Update
			beliefs().getUpdates().setAtOnce(false);
			beliefs().observe((TreeVariable) second, null);
			beliefs().choose(first);
			assertEquals("", said("decisionAssumes"));
		});
	}

	/** A state that was observed gets a row on its card even when it is unlikely; a state that was ruled out doesn't need one. */
	@Test
	public void aStateThatIsRuledOutTakesNoRowOfItsOwn() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("many states");
		Node a = addNode(network, new ProbabilisticNode(), "A", 12);
		PotentialTable chances = ((ProbabilisticNode) a).getProbabilityFunction();
		for (int i = 0; i < chances.tableSize(); i++) {
			chances.setValue(i, 1f / 12);
		}
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) a, Observation.isNot(11)));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			java.lang.reflect.Field field = NetworkBeliefs.class.getDeclaredField("shown");
			field.setAccessible(true);
			List<Integer> ranking = ((NodeBeliefs) field.get(beliefs())).getRanking(a, 5);
			assertTrue("" + ranking, ranking.indexOf(11) >= 5);
		});
	}

	/** Decisions have a part of their own in the list, above the nodes, in the order in which they are taken (#2993). */
	@Test
	public void theListShowsDecisionsAboveTheNodes() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/oil-wildcatter.net");
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			Container decisions = beliefs().getList().getDecisions();
			assertEquals(Arrays.asList("Seismic test?, yes  22.5", "Drill?, depends"), namesOf(decisions));
			List<String> tips = tipsOf(decisions);
			assertTrue("the words of the card's title line: " + tips, tips.get(0).endsWith(GuiWords.of("beliefCardExpectedValue"))
					&& tips.get(1).endsWith(GuiWords.of("beliefCardForEachResult")));
			ListModel<Node> nodes = beliefs().getList().getNodeList().getList().getModel();
			for (int i = 0; i < nodes.getSize(); i++) {
				assertFalse("a decision isn't listed twice", nodes.getElementAt(i) instanceof DecisionNode);
			}
			beliefs().choose(network.getNode("Drill"));
			assertEquals("the selected decision says so", Arrays.asList("Seismic test?, yes  22.5", "Drill?, depends, selected"), namesOf(decisions));
			beliefs().choose(network.getNode("Seismic"));
			assertEquals(Arrays.asList("Seismic test?, yes  22.5", "Drill?, depends"), namesOf(decisions));
			beliefs().getList().getNodeList().getFilterField().setText("Drill?");
			assertEquals("but the filter finds it", 1, beliefs().getList().getNodeList().getList().getModel().getSize());
		});
	}

	private static List<String> tipsOf(Container container) {
		List<String> tips = new ArrayList<String>();
		for (Component each : container.getComponents()) {
			if (each instanceof AbstractButton) {
				tips.add(((AbstractButton) each).getToolTipText((MouseEvent) null));
			} else if (each instanceof Container) {
				tips.addAll(tipsOf((Container) each));
			}
		}
		return tips;
	}

	private static List<String> namesOf(Container container) {
		List<String> names = new ArrayList<String>();
		for (Component each : container.getComponents()) {
			if (each instanceof AbstractButton) {
				names.add(each.getAccessibleContext().getAccessibleName());
			} else if (each instanceof Container) {
				names.addAll(namesOf((Container) each));
			}
		}
		return names;
	}

	/** As with a state, a click on an option decides it and another one takes it back. A row for a result isn't an option (#2993). */
	@Test
	public void aClickOnAnOptionDecidesIt() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/oil-wildcatter.net");
		open(network);
		seeBeliefs();
		TreeVariable test = (TreeVariable) network.getNode("Test"), drill = (TreeVariable) network.getNode("Drill");
		click("Drill", 0);
		assertFalse("a row for a result takes no click", drill.hasEvidence());
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(test);
			assertEquals("Best choice: yes", said("decisionHeading"));
			assertEquals("Expected value 22.5. The other option, \u201cno\u201d, has 20.0: 2.5 less.", said("decisionSentence"));
			assertEquals("These numbers assume the best choice in Drill? afterwards.\nThe nodes that come later show what follows from the best choice.",
					said("decisionAssumes"));
			assertEquals("nothing comes before it", "", said("assumedChoices"));
			beliefs().choose(drill); // only the utility comes after it
			assertEquals("These numbers assume the best choice: Seismic test? = \u201cyes\u201d.", said("assumedChoices"));
			assertEquals("", said("decisionAssumes"));
			Node structure = network.getNode("Seismic");
			beliefs().choose(structure);
			assertEquals("These numbers assume the best choice: Seismic test? = \u201cyes\u201d.", said("assumedChoices"));
			assertEquals(said("assumedChoices"), beliefs().getAssumedSentence(structure));
			BeliefCanvas canvas = beliefs().getCanvas();
			canvas.setShapes(Collections.singleton(structure), true);
			String heard = canvas.getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.endsWith("%. " + said("assumedChoices")));
			assertFalse(heard, heard.contains(".:"));
			canvas.setShapes(Collections.singleton(structure), false);
		});
		click("Test", 0);
		await(() -> test.hasEvidence());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("Decided: Seismic test? = \u201cyes\u201d", window.getStatus().getText().split(" \u00b7 ")[0]);
			beliefs().choose(test);
			assertEquals("You decided: yes", said("decisionHeading"));
			assertEquals("Expected value 22.5.", said("decisionSentence"));
			assertEquals("These numbers assume the best choice in Drill? afterwards.", said("decisionAssumes"));
			assertEquals("What did you decide?", ((JLabel) find(beliefs().getDetails(), "knowTitle")).getText());
			assertEquals("Nothing", ((WrappedText) find(beliefs().getDetails(), "dependsNone")).getText());
			assertTrue(find(beliefs().getDetails(), "editInModelBelow").isShowing());
			assertEquals("Take back \u201cyes\u201d", menuTexts(beliefs().menu(test, 0)));
			assertEquals("Decide \u201cno\u201d, Take back \u201cyes\u201d", menuTexts(beliefs().menu(test, 1)));
		});
		click("Test", 0);
		await(() -> !test.hasEvidence());
		click("Test", 1, 2, InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK); // "not no" is nothing to say about a decision
		EdtTestSupport.runOnEdt(() -> {
			Observation decided = observed().get(test);
			assertTrue(String.valueOf(decided), decided == null || decided.getExcluded().isEmpty());
		});
	}

	/** The words are longer in Portuguese, and no card cuts its node's name to make room for them (#2993). */
	@Test
	public void inPortugueseNoDecisionNetworkCutsAName() throws Throwable {
		Field words = PNCompilationPane.class.getDeclaredField("resource");
		words.setAccessible(true);
		Object before = words.get(null);
		words.set(null, ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), new Locale("pt", "BR")));
		try {
			for (String file : new String[] {"oil-wildcatter", "car_buyer"}) {
				closeProgram();
				ProbabilisticNetwork network = load("examples/bn/net/" + file + ".net");
				open("new", new FlatLightLaf(), network); // the look and fonts that people have
				seeBeliefs();
				EdtTestSupport.runOnEdt(() -> network.getNodes().stream().filter(node -> !(node instanceof UtilityNode))
						.forEach(node -> assertFalse(node.getName(), beliefs().getCanvas().isNameCut(node))));
			}
		} finally {
			words.set(null, before);
		}
	}

	/** No card can say yet that a number depends on an open decision, so such a network keeps today's view (#2993). */
	@Test
	public void aNumberAfterADecisionKeepsTodaysView() throws Throwable {
		ProbabilisticNetwork network = load("release-examples/bn/net/machine.net");
		DecisionNode decision = new DecisionNode();
		decision.setName("Service");
		decision.appendState("yes");
		decision.appendState("no");
		network.addNode(decision);
		network.addEdge(new Edge(decision, network.getNode("Load")));
		open(network);
		EdtTestSupport.runOnEdt(() -> named(window, "seeBeliefs").doClick(0));
		await(() -> window.isCompiled() && !window.isCompiling());
		EdtTestSupport.runOnEdt(() -> assertFalse(beliefs().fits()));
	}

	/** What the second look found: nothing claimed about a change that isn't known, no error on a utility, no "?" in the list (#2993). */
	@Test
	public void afterAnOpenDecisionNothingIsClaimedThatIsNotKnown() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/oil-wildcatter.net");
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe((TreeVariable) network.getNode("Oil"), Observation.is(2)));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(network.getNode("Seismic"));
			assertFalse("it did change", find(beliefs().getDetails(), "whatChanged").isShowing());
			assertEquals("", beliefs().getList().getNodeList().numberOf(network.getNode("Test"), 0));
			beliefs().choose(network.getNode("Cost"));
			beliefs().takeBackSelected();
		});
	}

	/** What was taken back and waits for the update still counts for the decisions, as it does for every card (#2993). */
	@Test
	public void thePlanIsThatOfTheLastUpdate() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/oil-wildcatter.net");
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		for (String node : new String[] {"Oil", "Test"}) {
			TreeVariable observed = (TreeVariable) network.getNode(node);
			observeAndUpdate(observed, Observation.is(node.equals("Oil") ? 2 : 1));
			EdtTestSupport.runOnEdt(() -> {
				String test = beliefs().getMostLikelyText(network.getNode("Test")), drill = beliefs().getMostLikelyText(network.getNode("Drill"));
				beliefs().observe(observed, null);
				assertTrue(beliefs().getUpdates().isOutOfDate());
				assertEquals(node, test, beliefs().getMostLikelyText(network.getNode("Test")));
				assertEquals(node, drill, beliefs().getMostLikelyText(network.getNode("Drill")));
				beliefs().getUpdates().update();
			});
			await(() -> !beliefs().getUpdates().isOutOfDate());
		}
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("yes  22.5", beliefs().getMostLikelyText(network.getNode("Test")));
			beliefs().getUpdates().setAtOnce(true);
		});
	}

	private void observeAndUpdate(TreeVariable node, Observation observation) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			beliefs().observe(node, observation);
			beliefs().getUpdates().update();
		});
		await(() -> !beliefs().getUpdates().isOutOfDate());
	}

	/** Cards don't jump: places and widths are the same, whatever is decided or observed (#2993). */
	@Test
	public void decisionsAndEvidenceNeverMoveACard() throws Throwable {
		ProbabilisticNetwork oil = load("examples/bn/net/oil-wildcatter.net");
		open(oil);
		seeBeliefs();
		keepsItsPlaces(oil, "Seismic", 1);
		keepsItsPlaces(oil, "Test", 0);
		String decided = saidName("Test", oil.getNode("Test")) + " = \u201c" + ((DecisionNode) oil.getNode("Test")).getStateAt(0) + "\u201d";
		assertStatus("Decided: " + decided, "Decidido: " + decided);
		ProbabilisticNetwork car = load("examples/bn/net/car_buyer.net");
		open(car);
		seeBeliefs();
		keepsItsPlaces(car, "D1", 1);
		keepsItsPlaces(car, "D2", 0);
	}

	private void keepsItsPlaces(ProbabilisticNetwork network, String name, int state) throws Throwable {
		List<Rectangle> before = new ArrayList<Rectangle>();
		EdtTestSupport.runOnEdt(() -> {
			network.getNodes().forEach(node -> before.add(beliefs().getCanvas().boxOf(node)));
			beliefs().observe((TreeVariable) network.getNode(name), Observation.is(state));
		});
		EdtTestSupport.runOnEdt(() -> {
			for (int i = 0; i < before.size(); i++) {
				Rectangle box = beliefs().getCanvas().boxOf(network.getNodes().get(i));
				String node = network.getNodes().get(i).getName() + " after " + name;
				assertEquals(node, before.get(i).getLocation(), box.getLocation());
				assertEquals(node, before.get(i).width, box.width);
			}
		});
	}

	/** @return an algorithm for which <i>Beliefs</i> has no cards: the numbers of its uncertain evidence mean something else */
	private static JunctionTreeAlgorithm withoutCards() {
		return new JunctionTreeAlgorithm() {
			@Override
			public boolean takesNewProbabilities() {
				return true;
			}
		};
	}

	/** Like a sampler: not a junction tree to the window, slow if asked, and it may stop early. The numbers are exact. */
	private static final class Sampler extends AbstractInferenceAlgorithm {
		private final JunctionTreeAlgorithm exact = new JunctionTreeAlgorithm();
		private final List<String> calls = Collections.synchronizedList(new ArrayList<String>());
		private volatile StatusNotice notice;
		private volatile int milliseconds;

		private void called(String what) {
			calls.add(what + (SwingUtilities.isEventDispatchThread() ? " on the event thread" : ""));
			try {
				Thread.sleep(milliseconds);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}

		@Override
		public void setNetwork(Graph network) {
			super.setNetwork(network);
			exact.setNetwork(network);
		}

		@Override
		public void run() {
			called("run");
			exact.run();
		}

		@Override
		public void reset() {
			called("reset");
			exact.reset();
		}

		@Override
		public void propagate() {
			called("propagate");
			exact.propagate();
		}

		@Override
		public void evidenceRemoved(INode node) {
			exact.evidenceRemoved(node);
		}

		@Override
		public StatusNotice getStatusNotice() {
			return notice;
		}

		@Override
		public String getName() {
			return "Test sampling";
		}

		@Override
		public String getDescription() {
			return "";
		}
	}

	private Sampler sample() throws Throwable {
		Sampler sampler = new Sampler();
		EdtTestSupport.runOnEdt(() -> {
			sampler.setNetwork(window.getSingleEntityNetwork());
			window.getController().setInferenceAlgorithm(sampler);
		});
		return sampler;
	}

	/** Another algorithm has cards too. Its observations wait for <i>Update now</i>, and the status line has its name. */
	@Test
	public void anotherAlgorithmHasCards() throws Throwable {
		open(load(ASIA));
		Sampler sampler = sample();
		seeBeliefs();
		float[] before = {0};
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertFalse("it may be slow", beliefs().getUpdates().isAtOnce());
			assertNull("it has no junction tree", find(more(), "moreJunctionTree"));
			assertNotNull(find(more(), "moreOpenCopy"));
			before[0] = belief("L", 0);
		});
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().getUpdates().isOutOfDate());
			assertEquals(before[0], belief("L", 0), 0);
			named(more(), "moreUpdateNow").doClick(0);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(belief("L", 0) > 5 * before[0]);
			String status = window.getStatus().getText();
			assertTrue(status, status.contains(" \u00b7 Test sampling, "));
			sampler.notice = new StatusNotice("Stopped early", "Less exact");
		});
		click("S", 0);
		EdtTestSupport.runOnEdt(() -> named(more(), "moreUpdateNow").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			String status = window.getStatus().getText();
			assertTrue("in the place of the time: " + status, status.endsWith(" \u00b7 Stopped early"));
			assertEquals("Less exact", window.getStatus().getToolTipText());
			sampler.notice = null;
		});
		assertFalse(sampler.calls.toString(), sampler.calls.contains("propagate on the event thread"));
	}

	/** Beliefs opens with evidence: what a sampler has to draw again for it isn't drawn on the event thread. */
	@Test
	public void openingWithEvidenceKeepsTheWindowAlive() throws Throwable {
		open(load(ASIA));
		Sampler sampler = sample();
		seeBeliefs();
		float[] without = {0}, with = {0};
		without[0] = belief("L", 0);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		await(() -> !beliefs().getUpdates().isRunning());
		with[0] = belief("L", 0);
		sampler.milliseconds = 400;
		sampler.calls.clear();
		EdtTestSupport.runOnEdt(() -> {
			window.showCompiledNetwork(true);
			assertTrue("the calculation goes on", beliefs().getUpdates().isRunning());
			assertFalse(beliefs().getUpdates().isBeforeEvidenceKnown());
		});
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Arrays.asList("propagate", "propagate"), new ArrayList<String>(sampler.calls)); // without it, and with it
			assertEquals(with[0], belief("L", 0), 1e-5);
			assertEquals(without[0], beliefs().getUpdates().getBeliefsBeforeEvidence((TreeVariable) node("L"))[0], 1e-5);
			assertFalse(beliefs().getUpdates().isOutOfDate());
		});
	}

	/** The most probable explanation marks its states with 100 % when it propagates, also without evidence. Taking it back resets it. */
	@Test
	public void withoutEvidenceTheBeliefsAreThoseOfCompiling() throws Throwable {
		open(load(ASIA));
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() {
			@Override
			public void propagate() {
				super.propagate();
				for (Node node : getNet().getNodes()) {
					((TreeVariable) node).setMarginalAt(0, 1);
				}
			}
		}));
		seeBeliefs();
		float compiled = belief("L", 0);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(1, belief("L", 0), 0);
		EdtTestSupport.runOnEdt(() -> window.showCompiledNetwork(true)); // opens with evidence
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(compiled, beliefs().getUpdates().getBeliefsBeforeEvidence((TreeVariable) node("L"))[0], 1e-5);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		await(() -> !beliefs().getUpdates().isRunning());
		assertTrue(observed().isEmpty());
		assertEquals(compiled, belief("L", 0), 1e-5);
	}

	/** The strengths of arcs are drawn in today's view, so it stays. */
	@Test
	public void theStrengthsOfArcsKeepTheirView() throws Throwable {
		open(load(ASIA));
		class Strengths extends JunctionTreeAlgorithm implements IEdgeStrengthAlgorithm {
			@Override
			public Float getStrength(Edge edge) { return null; }

			@Override
			public Float getStrengthNormalized(Edge edge) { return null; }

			@Override
			public void setStrength(Edge edge, Float strength) {}

			@Override
			public void clearStrength() {}

			@Override
			public Map<Edge, Float> getAllStrength() { return null; }

			@Override
			public Map<INode, Integer> getMainStates() { return null; }

			@Override
			public void setMainStates(Map<INode, Integer> mainStates) {}

			@Override
			public void backupAndCloneNet(ProbabilisticNetwork original, boolean overwrite) {}

			@Override
			public void restoreNetBackup(boolean delete) {}

			@Override
			public float getStrengthThreshold() { return 0; }

			@Override
			public void setStrengthThreshold(float strengthThreshold) {}
		}
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(new Strengths()));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
		});
	}

	/** Says that it looks for an explanation, as the two of the plug-in do. */
	private static final class Explaining extends JunctionTreeAlgorithm {
		private final boolean least;

		private Explaining(boolean least) {
			this.least = least;
		}

		@Override
		public boolean isAlgorithmWithNormalization() {
			return false;
		}

		@Override
		public boolean isLeastProbableExplanation() {
			return least;
		}
	}

	@Test
	public void anExplanationKeepsTodaysViewUnderALineThatSaysWhatItIs() throws Throwable {
		open(load(ASIA));
		ResourceBundle words = ResourceController.newInstance().getBundle(GuiResources.class.getName());
		for (boolean least : new boolean[] { false, true }) {
			EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(new Explaining(least)));
			if (!least) {
				seeBeliefs();
			} else {
				EdtTestSupport.runOnEdt(() -> assertTrue(window.getController().compileNetwork()));
				await(() -> window.isCompiled() && !window.isCompiling());
			}
			EdtTestSupport.runOnEdt(() -> {
				frame.validate();
				assertFalse(beliefs().isOpen());
				JTextPane line = (JTextPane) find(window, "explanationLine");
				assertTrue(line.isShowing());
				String key = least ? "explanationLeast" : "explanationMost";
				assertEquals(words.getString(key + "Name") + " " + words.getString(key + "Text"), line.getText());
				assertTrue(find(window, "todayBeliefs").isShowing());
				assertTrue(find(window, "todayOptions").isShowing());
			});
		}
		// in a narrow window the line gets more lines; the window of the program stays maximized here
		JFrame narrow = new JFrame();
		ExplanationLine[] alone = new ExplanationLine[1];
		EdtTestSupport.runOnEdt(() -> {
			alone[0] = new ExplanationLine(UIManager.getIcon("OptionPane.informationIcon"), words);
			alone[0].explain(false);
			alone[0].setVisible(true);
			narrow.add(alone[0], BorderLayout.NORTH);
			narrow.setSize(420, 300);
			narrow.setVisible(true);
		});
		EdtTestSupport.settle();
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			JTextPane line = (JTextPane) find(alone[0], "explanationLine");
			assertTrue("it wraps " + line.getSize(), line.getHeight() > 1.5 * line.getFontMetrics(line.getFont()).getHeight());
			assertTrue("and is not cut " + line.getSize() + " " + line.getPreferredSize(), line.getHeight() >= line.getPreferredSize().height);
			narrow.dispose();
		});
		EdtTestSupport.runOnEdt(() -> {
			beliefs().setInferenceAlgorithm(new JunctionTreeAlgorithm());
		});
		await(() -> window.isCompiled() && !window.isCompiling() && beliefs().isOpen());
		EdtTestSupport.runOnEdt(() -> assertFalse(find(window, "explanationLine").isShowing()));
	}

	/** What <i>MSBNController</i> does with a section, which leaves the compiled network only with the MSBN's own button. */
	@Test
	public void noModelChoiceWhereTheButtonForEditModeIsHidden() throws Throwable {
		open(load(ASIA));
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(new Explaining(false)));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> assertTrue(find(window, "todayBeliefs").isShowing()));
		EdtTestSupport.runOnEdt(() -> window.getNetWindowCompilation().getEditMode().setVisible(false));
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(find(window, "todayBeliefs").isShowing());
			assertFalse(find(window, "todayToModel").isShowing());
			window.getNetWindowCompilation().getEditMode().setVisible(true);
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> assertTrue(find(window, "todayToModel").isShowing()));
	}

	/** After a switch of algorithm the evidence is entered again: a sampler draws all its samples for that, so not on the event thread. */
	@Test
	public void aSwitchEntersTheEvidenceInTheBackground() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		click("S", 1);
		float before = belief("L", 0);
		Sampler sampler = new Sampler();
		sampler.milliseconds = 100;
		EdtTestSupport.runOnEdt(() -> beliefs().setInferenceAlgorithm(sampler));
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertSame(sampler, window.getController().getInferenceAlgorithm());
			assertTrue(sampler.calls.toString(), sampler.calls.contains("propagate"));
			for (String call : sampler.calls) {
				assertFalse(sampler.calls.toString(), call.endsWith("on the event thread"));
			}
			assertEquals(before, belief("L", 0), 1e-5);
			assertEquals(2, beliefs().getUpdates().getCounted().size());
			assertFalse(beliefs().getUpdates().isOutOfDate());
		});
	}

	/** If the new algorithm has no answer for the evidence, a message says so, and the window takes input again. */
	@Test
	public void aSwitchWithoutAnAnswerSaysSo() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		List<String> messages = new ArrayList<String>();
		JunctionTreeAlgorithm none = new JunctionTreeAlgorithm() {
			@Override
			public void propagate() {
				throw new IllegalStateException("no sample agrees" + (SwingUtilities.isEventDispatchThread() ? " on the event thread" : ""));
			}
		};
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message
					+ (SwingUtilities.isEventDispatchThread() ? "" : " off the event thread")));
			beliefs().setInferenceAlgorithm(none);
		});
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(messages.toString(), messages.contains("no sample agrees"));
			assertTrue(window.isCompiled());
		});
	}

	/** Like absorption: an update deletes the nodes with a state observed. What it says before that is up to the test. */
	public static final class Changing extends JunctionTreeAlgorithm { // a copy makes its own
		private Function<Changing, List<INode>> answer = Changing::observed;
		private boolean newProbabilities;
		private boolean unnormalized;
		private volatile int updates;
		private volatile RuntimeException refusal;
		/** Whether what an observed root said goes into the tables of its effects, as absorbing it does. */
		private boolean absorbsRoots;
		private static volatile boolean failNextCompile;

		@Override
		public void run() {
			if (failNextCompile) {
				failNextCompile = false;
				throw new IllegalStateException("not this network");
			}
			super.run();
		}

		private List<INode> observed() {
			List<INode> all = new ArrayList<INode>();
			for (Node node : getNet().getNodes()) {
				if (((TreeVariable) node).hasEvidence() && !((TreeVariable) node).hasLikelihood() && !((TreeVariable) node).isNegativeFinding()) {
					all.add(node);
				}
			}
			return all;
		}

		@Override
		public boolean propagationChangesNetwork() {
			return true;
		}

		@Override
		public boolean takesNewProbabilities() {
			return newProbabilities;
		}

		@Override
		public boolean isAlgorithmWithNormalization() {
			return !unnormalized;
		}

		@Override
		public List<INode> getNodesToBeRemoved() {
			return answer.apply(this);
		}

		@Override
		public void propagate() {
			updates++;
			if (refusal != null) {
				throw refusal;
			}
			List<INode> gone = observed();
			super.propagate();
			JunctionTreeAlgorithm.checkEvidence(this); // before anything goes
			if (absorbsRoots) {
				gone.forEach(NetworkBeliefsTest::absorb);
			}
			gone.forEach(node -> getNet().removeNode((Node) node));
		}
	}

	/** Gives each effect of an observed root with two states the rows of that state for the other one too. */
	private static void absorb(INode root) {
		int state = root.getStatesSize() > 0 && ((TreeVariable) root).getEvidence() == 0 ? 0 : 1;
		for (Node effect : ((Node) root).getChildren()) {
			PotentialTable table = ((ProbabilisticNode) effect).getProbabilityFunction();
			int step = 1;
			for (int i = 0; table.getVariableAt(i) != root; i++) {
				step *= table.getVariableAt(i).getStatesSize();
			}
			for (int cell = 0; cell < table.tableSize(); cell++) {
				table.setValue(cell, table.getValue(cell + (state - cell / step % 2) * step));
			}
		}
	}

	private Changing switchToChanging(Changing algorithm) throws Throwable {
		EdtTestSupport.runOnEdt(() -> beliefs().setInferenceAlgorithm(algorithm));
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		return algorithm;
	}

	private String word(String key, Object... values) {
		String text = ResourceController.newInstance().getBundle(GuiResources.class.getName()).getString(key);
		return values.length == 0 ? text : MessageFormat.format(text, values);
	}

	private String updateLine() {
		return beliefs().getUpdateLine().getAccessibleContext().getAccessibleName();
	}

	private void updateHere() throws Throwable {
		EdtTestSupport.runOnEdt(() -> named(beliefs(), "updateHere").doClick(0));
		await(() -> !window.isCompiling());
	}

	/** The line says what goes before it does, the observations wait, and one update brings the beliefs that a junction tree has. */
	@Test
	public void anUpdateThatRemovesNodesWaitsAndSaysSo() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		click("S", 1);
		float expected = belief("L", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().clear());
		await(() -> !beliefs().getUpdates().isRunning());
		float without = belief("L", 0);
		Changing algorithm = switchToChanging(new Changing());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertFalse(beliefs().getUpdateLine().isVisible());
		});
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> assertEquals(word("beliefsNotCounted") + " " + word("updateRemovesOne"), updateLine()));
		click("S", 1);
		String[] names = new String[2];
		EdtTestSupport.runOnEdt(() -> {
			names[0] = NamesPreference.isFull() ? NamesPreference.fullNameOf(node("X")) : "X";
			names[1] = NamesPreference.isFull() ? NamesPreference.fullNameOf(node("S")) : "S";
			assertTrue(beliefs().getUpdateLine().isVisible());
			assertEquals(word("beliefsNotCounted") + " " + word("updateRemoves", 2), updateLine());
			assertEquals(without, belief("L", 0), 1e-6);
			assertFalse("asking leaves nothing in the nodes", node("X").hasEvidence());
			assertNotEquals(1, node("X").getMarginalAt(0), 0.01);
			beliefs().getUpdates().setAtOnce(true); // it can't be switched on
			beliefs().getUpdates().update();
			assertEquals(0, algorithm.updates);
			assertTrue(steps().canUndo());
		});
		updateHere();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, algorithm.updates);
			assertTrue(beliefs().isOpen());
			assertNull(node("X"));
			assertNull(node("S"));
			assertEquals(6, beliefs().getNodes().size());
			assertEquals(expected, belief("L", 0), 1e-5);
			assertTrue(observed().isEmpty());
			assertFalse(beliefs().getUpdateLine().isVisible());
			assertFalse(steps().canUndo());
			assertTrue(steps().isNetworkUpdated());
			String status = window.getStatus().getText();
			assertTrue(status, status.equals(word("updateRemoved", names[0] + ", " + names[1])) || status.equals(word("updateRemoved", names[1] + ", " + names[0])));
		});
		click("D", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(steps().canUndo());
			assertFalse(steps().isNetworkUpdated());
			steps().undo();
			assertTrue(observed().isEmpty());
			assertEquals(expected, belief("L", 0), 1e-5);
		});
	}

	private ViewSteps steps() {
		return beliefs().getSteps();
	}

	@Test
	public void theLineHasOtherWordsIfNoNodeGoesOrNobodyKnows() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		Changing algorithm = switchToChanging(new Changing());
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("X"), Observation.isNot(0)));
		EdtTestSupport.runOnEdt(() -> assertEquals(word("beliefsNotCounted") + " " + word("updateWrites"), updateLine()));
		algorithm.answer = each -> null;
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("S"), Observation.isNot(0)));
		EdtTestSupport.runOnEdt(() -> assertEquals(word("beliefsNotCounted") + " " + word("updateChanges"), updateLine()));
		algorithm.answer = each -> {
			throw new IllegalStateException("no idea");
		};
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("S"), null));
		EdtTestSupport.runOnEdt(() -> assertEquals(word("beliefsNotCounted") + " " + word("updateChanges"), updateLine()));
		updateHere();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(word("updateChanged"), window.getStatus().getText());
			assertEquals(8, beliefs().getNodes().size());
			assertTrue(observed().isEmpty());
			assertFalse(node("X").hasEvidence());
		});
	}

	/** Evidence that was there before the switch waits too: the update would change the network without being asked. */
	@Test
	public void evidenceFromBeforeTheSwitchWaits() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		float without = belief("L", 0);
		click("X", 0);
		Changing algorithm = switchToChanging(new Changing());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(0, algorithm.updates);
			assertEquals(1, observed().size());
			assertTrue(beliefs().getUpdateLine().isVisible());
			assertEquals(without, belief("L", 0), 1e-6);
			assertNotEquals(1, belief("X", 0), 0.01);
			assertFalse(node("X").hasEvidence());
		});
	}

	@Test
	public void anUpdateWithoutAnAnswerChangesNothing() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		Changing algorithm = switchToChanging(new Changing());
		click("X", 0);
		float before = belief("L", 0);
		String[] said = {"updateTooLarge", "updateImpossible"};
		RuntimeException[] why = {new TableTooLargeException(1L << 40), new ImpossibleEvidenceException("no", false)};
		for (int i = 0; i < said.length; i++) {
			algorithm.refusal = why[i];
			updateHere();
			String expected = word(said[i]);
			int step = i;
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(expected, window.getStatus().getText());
				assertEquals(8, beliefs().getNodes().size());
				assertEquals(1, observed().size());
				if (why[step] instanceof ImpossibleEvidenceException) { // the line that says why stands in its place (#3001)
					Container line = (Container) find(beliefs(), "beliefsRefusal");
					assertTrue(line.isVisible());
					assertFalse(beliefs().getUpdateLine().isVisible());
					named(line, "beliefsRefusalClose").doClick(0);
				}
				assertTrue(beliefs().getUpdateLine().isVisible());
				assertEquals(before, belief("L", 0), 0);
				assertFalse(node("X").hasEvidence());
				assertTrue(steps().canUndo());
			});
		}
		algorithm.refusal = null;
		updateHere();
		EdtTestSupport.runOnEdt(() -> assertNull(node("X")));
	}

	/** Likelihoods from before the switch don't come back as new probabilities, also not with <i>Undo</i>. */
	@Test
	public void likelihoodsAreForgottenByAnAlgorithmThatTakesNewProbabilities() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("S"), Observation.uncertain(1, 0.5f)));
		await(() -> !beliefs().getUpdates().isRunning());
		Changing algorithm = new Changing();
		algorithm.newProbabilities = true;
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().setErrorReporter((title, message) -> { }));
		switchToChanging(algorithm);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertTrue(observed().isEmpty());
			while (steps().canUndo()) {
				steps().undo();
				assertTrue("likelihoods don't come back as probabilities", observed().isEmpty());
			}
			beliefs().observe(node("S"), Observation.uncertain(0.2f, 0.8f));
			assertEquals(word("beliefsNotCounted") + " " + word("updateWrites"), updateLine());
		});
	}

	/** Two states ruled out are entered as numbers, which for such an algorithm would be probabilities. So the second one takes the place of the first. */
	@Test
	public void withNewProbabilitiesOneStateIsRuledOut() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("three");
		ProbabilisticNode level = new ProbabilisticNode();
		level.setName("Level");
		for (String state : new String[] {"low", "middle", "high"}) {
			level.appendState(state);
		}
		PotentialTable table = level.getProbabilityFunction();
		table.addVariable(level);
		for (int i = 0; i < 3; i++) {
			table.setValue(i, new float[] {0.2f, 0.3f, 0.5f}[i]);
		}
		network.addNode(level);
		open(network);
		seeBeliefs();
		excludeWithMenu("Level", 0);
		excludeWithMenu("Level", 1);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Observation.isNoneOf(Arrays.asList(0, 1)), observed().get(node("Level")));
			beliefs().clear();
		});
		await(() -> !beliefs().getUpdates().isRunning());
		Changing algorithm = new Changing();
		algorithm.newProbabilities = true;
		switchToChanging(algorithm);
		excludeWithMenu("Level", 0);
		excludeWithMenu("Level", 1);
		EdtTestSupport.runOnEdt(() -> assertEquals(Observation.isNot(1), observed().get(node("Level"))));
		updateHere();
		EdtTestSupport.runOnEdt(() -> assertEquals(0.2 / 0.7, belief("Level", 0), 1e-5));
	}

	private void excludeWithMenu(String node, int state) throws Throwable {
		EdtTestSupport.runOnEdt(() -> named(beliefs().menu(node(node), state), "stateNot").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
	}

	/** Opening a file never changes its network: the evidence that it has waits like any other. */
	@Test
	public void evidenceOfTheFileWaitsToo() throws Throwable {
		File file = File.createTempFile("found", ".dne");
		try {
			java.nio.file.Files.write(file.toPath(), ("bnet found {\nnode A {\n kind = NATURE;\n discrete = TRUE;\n states = (yes, no);\n parents = ();\n"
					+ " probs = (0.3, 0.7);\n evidence = yes;\n };\nnode B {\n kind = NATURE;\n discrete = TRUE;\n states = (yes, no);\n parents = (A);\n"
					+ " probs = ((0.9, 0.1), (0.2, 0.8));\n };\n};\n").getBytes("US-ASCII"));
			unbbayes.io.DneIO io = new unbbayes.io.DneIO();
			open((ProbabilisticNetwork) io.load(file));
			Changing algorithm = new Changing();
			EdtTestSupport.runOnEdt(() -> {
				algorithm.setNetwork(window.getSingleEntityNetwork());
				window.getController().setInferenceAlgorithm(algorithm);
				window.getController().getSENController().setFileEvidence(io.getEvidence());
			});
			seeBeliefs();
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(0, algorithm.updates);
				assertEquals(2, beliefs().getNodes().size());
				assertEquals(1, observed().size());
				assertEquals(0.3, belief("A", 0), 1e-6);
				assertTrue(beliefs().getUpdateLine().isVisible());
			});
			updateHere();
			EdtTestSupport.runOnEdt(() -> {
				assertNull(node("A"));
				assertEquals(0.9, belief("B", 0), 1e-6);
			});
		} finally {
			file.delete();
		}
	}

	/** <i>Undo</i> is off after it, and says why, until there is something to undo again. */
	@Test
	public void undoSaysThatTheUpdateStays() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		switchToChanging(new Changing());
		click("X", 0);
		String removed = saidName("X");
		updateHere();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(word("updateRemovedOne", removed), window.getStatus().getText());
			window.setSelected(true);
			WordTool undo = undoTool(frame.getContentPane());
			((MainToolBar) SwingUtilities.getAncestorOfClass(MainToolBar.class, undo)).refresh();
			assertFalse(undo.isEnabled());
			assertEquals(word("undoNotUpdate"), undo.getToolTipText());
		});
		click("D", 0);
		EdtTestSupport.runOnEdt(() -> {
			WordTool undo = undoTool(frame.getContentPane());
			((MainToolBar) SwingUtilities.getAncestorOfClass(MainToolBar.class, undo)).refresh();
			assertTrue(undo.isEnabled());
			assertNotEquals(word("undoNotUpdate"), undo.getToolTipText());
		});
	}

	private WordTool undoTool(Container in) {
		for (Component each : in.getComponents()) {
			WordTool found = each instanceof WordTool && word("undoItem").equals(((WordTool) each).getText())
					&& SwingUtilities.getAncestorOfClass(MainToolBar.class, each) != null ? (WordTool) each
					: each instanceof Container ? undoTool((Container) each) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** The menu can't switch <i>Update while I work</i> on, and has no key for an update that nobody can take back. */
	@Test
	public void theMenuLeavesTheUpdateToTheLine() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		switchToChanging(new Changing());
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			JPopupMenu menu = more();
			AbstractButton atOnce = named(menu, "moreAtOnce");
			assertFalse(atOnce.isEnabled());
			assertFalse(atOnce.isSelected());
			assertEquals(word("moreAtOnceNot"), atOnce.getToolTipText());
			assertFalse(named(menu, "moreUpdateNow").isEnabled());
		});
	}

	/**
	 * After <i>Update here</i> the file still has the old network: closing asks, <i>Don't save</i> leaves the file, and <i>Save as</i> writes
	 * what the user saw (#2989).
	 */
	@Test
	public void afterUpdateHereTheFileChangesOnlyWithSaving() throws Throwable {
		File file = folder.newFile("asia.net");
		Files.copy(new File(ASIA).toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		byte[] original = Files.readAllBytes(file.toPath());
		updateHereWithA(file);
		SwingUtilities.invokeLater(window::doDefaultCloseAction);
		await(() -> question(JOptionPane.class) != null);
		EdtTestSupport.runOnEdt(() -> {
			JDialog asked = question(JOptionPane.class);
			assertEquals(word("closeQuestionTitle"), asked.getTitle());
			((JButton) find(asked.getContentPane(), part -> part instanceof JButton
					&& word("closeDontSave").equals(((JButton) part).getText()))).doClick(0);
		});
		await(() -> window.isClosed());
		assertArrayEquals(original, Files.readAllBytes(file.toPath()));

		updateHereWithA(file);
		Map<String, Float> beliefsThen = new TreeMap<String, Float>();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().getNodes().forEach(node -> beliefsThen.put(node.getName(), belief(node.getName(), 0)));
			window.setSelected(true);
		});
		File other = new File(folder.getRoot(), "updated.net");
		SwingUtilities.invokeLater(() -> frame.saveSelectedWindow(true)); // File > Save as
		await(() -> question(JFileChooser.class) != null);
		EdtTestSupport.runOnEdt(() -> {
			JFileChooser chooser = (JFileChooser) find(question(JFileChooser.class).getContentPane(), part -> part instanceof JFileChooser);
			chooser.setSelectedFile(other);
			chooser.approveSelection();
		});
		await(() -> other.length() > 0 && !window.hasUnsavedChanges());
		assertArrayEquals(original, Files.readAllBytes(file.toPath()));
		open(load(other.getPath()));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(7, beliefsThen.size());
			assertEquals(beliefsThen.size(), beliefs().getNodes().size());
			beliefsThen.forEach((name, belief) -> assertEquals(name, belief, belief(name, 0), 1e-5));
		});
	}

	private void updateHereWithA(File file) throws Throwable {
		open(load(file.getPath()));
		EdtTestSupport.runOnEdt(() -> window.setFile(file));
		seeBeliefs();
		Changing algorithm = switchToChanging(new Changing());
		algorithm.absorbsRoots = true;
		click("A", 0);
		updateHere();
	}

	/** @return the dialog that shows such a part; null if none does */
	private static JDialog question(Class<? extends Component> holding) {
		for (Window each : Window.getWindows()) {
			if (each instanceof JDialog && each.isShowing() && find(((JDialog) each).getContentPane(), holding::isInstance) != null) {
				return (JDialog) each;
			}
		}
		return null;
	}

	/** A plug-in that puts the compiled network into a panel of its own keeps it, as LPE does. */
	@Test
	public void aPlugInsOwnPanelStays() throws Throwable {
		open(load(ASIA));
		sample();
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JTabbedPane own = new javax.swing.JTabbedPane();
			own.add("Probability", window.getNetWindowCompilation());
			window.getContentPane().add(own, NetworkWindow.PN_PANE_PN_COMPILATION_PANE);
		});
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
		});
	}

	/** Such as the panel that LPE's algorithm puts in the place of the canvas. */
	@Test
	public void anAlgorithmWithoutCardsShowsAsToday() throws Throwable {
		open(load(ASIA));
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(withoutCards()));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm());
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("and Core's algorithm brings the cards", beliefs().isOpen());
			assertTrue(beliefs().isShowing());
			window.getController().setInferenceAlgorithm(withoutCards());
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
		});
	}

	private JPopupMenu more() {
		return ((BeliefsHeader) find(window, "beliefsHeader")).menu(window.getNetWindowCompilation(), beliefs(),
				ResourceController.newInstance().getBundle(GuiResources.class.getName()));
	}

	/** Each key that <i>More</i> shows works, on the cards and in the list. <i>Print…</i> has its key from the menu <i>File</i>. */
	@Test
	public void theKeysOfMoreWork() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			List<String> silent = new ArrayList<String>();
			int keys = 0;
			for (Component entry : more().getComponents()) {
				javax.swing.KeyStroke key = entry instanceof javax.swing.JMenuItem ? ((javax.swing.JMenuItem) entry).getAccelerator() : null;
				if (key != null && !"filePrint".equals(entry.getName())) {
					keys++;
					for (JComponent on : Arrays.<JComponent>asList(beliefs().getCanvas(), nodeList().getList())) {
						if (!press(on, key.getKeyCode(), key.getModifiers())) {
							silent.add(entry.getName());
						}
					}
				}
			}
			assertEquals(Collections.emptyList(), silent);
			assertEquals("Update now and the filter", 2, keys);
		});
		filter("A", "X"); // the key opened its window
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("AX", shownCards());
			window.getGraphPane().getSearchPopup().dispose(); // there is one for all networks
		});
	}

	/** Presses the key as a user does who is there. @return whether anything took it */
	private static boolean press(JComponent on, int key, int modifiers) {
		return javax.swing.SwingUtilities.processKeyBindings(new KeyEvent(on, KeyEvent.KEY_PRESSED, 0,
				modifiers & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK | InputEvent.ALT_DOWN_MASK),
				key, KeyEvent.CHAR_UNDEFINED));
	}

	/** <i>More</i> has the junction tree, in a tab of its own, and the options. */
	@Test
	public void moreHasTheJunctionTreeAndTheOptions() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			JPopupMenu menu = more();
			assertEquals(isPortuguese() ? "\u00c1rvore de jun\u00e7\u00e3o" : "Junction tree", named(menu, "moreJunctionTree").getText());
			assertEquals(isPortuguese() ? "Op\u00e7\u00f5es\u2026" : "Options\u2026", named(menu, "moreOptions").getText());
			int windows = frame.getDesktop().getAllFrames().length;
			named(menu, "moreJunctionTree").doClick(0);
			assertEquals(windows + 1, frame.getDesktop().getAllFrames().length);
			assertTrue("the network stays as it is", beliefs().isOpen());
		});
	}

	/** Chooses these rows in the filter's window, as the user does with the keyboard. */
	private void filter(String... names) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JTable table = (JTable) find((Container) window.getGraphPane().getSearchPopup(), each -> each instanceof JTable);
			table.clearSelection();
			for (int row = 0; row < table.getRowCount(); row++) {
				if (Arrays.asList(names).contains(table.getValueAt(row, 0))) {
					table.addRowSelectionInterval(row, row);
				}
			}
			for (KeyListener each : table.getKeyListeners()) {
				each.keyReleased(new KeyEvent(table, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
			}
		});
	}

	/** @return the names of the nodes whose cards show */
	private String shownCards() {
		StringBuilder names = new StringBuilder();
		cards().forEach((name, box) -> names.append(box == null ? "" : name));
		return names.toString();
	}

	private static BufferedImage paint(JComponent picture) {
		BufferedImage image = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		picture.paint(g);
		g.dispose();
		return image;
	}

	private static int count(BufferedImage image, Color colour) {
		int count = 0;
		for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
			count += (pixel & 0xffffff) == (colour.getRGB() & 0xffffff) ? 1 : 0;
		}
		return count;
	}

	private static boolean same(BufferedImage one, BufferedImage other) {
		return one.getWidth() == other.getWidth() && one.getHeight() == other.getHeight()
				&& Arrays.equals(one.getRGB(0, 0, one.getWidth(), one.getHeight(), null, 0, one.getWidth()),
						other.getRGB(0, 0, one.getWidth(), one.getHeight(), null, 0, one.getWidth()));
	}

	/** Today's filter hides the other cards. Those that stay don't move, and a dashed line joins two that are connected through hidden ones. */
	@Test
	public void theFilterHidesCards() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		Map<String, Rectangle> before = cards();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(window.getSingleEntityNetwork().getNode("T"));
			named(more(), "moreFilter").doClick(0);
		});
		filter("A", "X", "T");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("ATX", shownCards());
			assertEquals("T", beliefs().getCanvas().getSelectedNode().getName());
		});
		filter("A", "X");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("AX", shownCards());
			assertEquals(before.get("A"), cards().get("A"));
			assertEquals(before.get("X"), cards().get("X"));
			assertNull("what is hidden isn't selected", beliefs().getCanvas().getSelectedNode());
			assertNull(beliefs().getList().getNodeList().getSelectedNode());
			beliefs().getCanvas().selectAll();
			assertEquals(2, beliefs().getCanvas().getSelectedNodes().size());
			beliefs().getCanvas().setSelectedNode(null);
			assertTrue("a line from A to X", count(paint(beliefs().getCanvas().getPicture()), CanvasPalette.current().arc()) > 20);
		});
		int[] without = new int[1];
		filter("A");
		EdtTestSupport.runOnEdt(() -> without[0] = count(paint(beliefs().getCanvas().getPicture()), CanvasPalette.current().arc()));
		assertEquals("no line without the other end", 0, without[0]);
		filter();
		EdtTestSupport.runOnEdt(() -> assertEquals("nothing chosen shows everything", "ABDELSTX", shownCards()));
		filter("A", "X");
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().getSearchPopup().dispose());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("ABDELSTX", shownCards());
			assertEquals(before, cards());
			named(more(), "moreFilter").doClick(0);
		});
		filter("A", "X");
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane()); // as Undo does
		runQueued();
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("the filter ends with the view", "ABDELSTX", shownCards());
			assertNull(window.getGraphPane().getSearchPopup());
		});
	}

	/** <i>Open a copy</i> shows the copy's cards, with the same evidence. */
	@Test
	public void aCopyFromBeliefs() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		float smoker = belief("S", 0);
		NetworkWindow original = window;
		EdtTestSupport.runOnEdt(() -> named(more(), "moreOpenCopy").doClick(0));
		EdtTestSupport.runOnEdt(() -> window = (NetworkWindow) frame.getSelectedWindow());
		assertTrue("a window of its own", window != original);
		await(() -> window.isCompiled() && !window.isCompiling() && beliefs().isOpen() && !beliefs().getUpdates().getObservations().isEmpty());
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(smoker, belief("S", 0), 1e-6f);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, beliefs().getUpdates().getObservations().size());
			assertTrue(original.getBeliefs().isOpen());
		});
	}

	/** What is printed or saved from <i>Beliefs</i> are the cards and the tables of the nodes that are selected there. */
	@Test
	public void theCardsAreWhatIsPrinted() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		List<String> done = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(named(more(), "filePrint").isEnabled());
			assertTrue(named(more(), "filePicture").isEnabled());
			beliefs().getCanvas().setSelectedNode(null);
			NetworkController recorder = new NetworkController(window.getSingleEntityNetwork(), window) {
				private void cards(String what, JComponent network) {
					assertTrue("not today's canvas", network != window.getGraphPane());
					assertTrue("with the cards", count(paint(network), CanvasPalette.current().arc()) > 100);
					done.add(what);
				}

				@Override
				public void printNet(JComponent network, Rectangle rectangle) {
					assertEquals(network.getSize(), rectangle.getSize());
					cards("print", network);
				}

				@Override
				public void previewPrintNet(JComponent network, Rectangle rectangle) {
					assertEquals(network.getSize(), rectangle.getSize());
					cards("preview", network);
				}

				@Override
				public void saveNetImage(JComponent picture) {
					cards("save", picture);
				}

				@Override
				public void printTable() {
					done.add("print " + window.getGraphPane().getSelectedGroup());
				}

				@Override
				public void saveTableImage(Node node) {
					done.add("save " + node.getName());
				}
			};
			assertFalse("no table without a node", choose(recorder, false, "table", null));
			choose(recorder, false, "network", "print");
			choose(recorder, false, "network", "preview");
			choose(recorder, true, "network", "save");
			beliefs().getCanvas().setSelectedNodes(Arrays.asList(window.getSingleEntityNetwork().getNode("D"), window.getSingleEntityNetwork().getNode("L")));
			assertTrue(choose(recorder, false, "table", "print"));
			assertTrue(choose(recorder, true, "table", "save"));
			assertEquals(5, done.size());
			assertEquals(Arrays.asList("print", "preview", "save"), done.subList(0, 3));
			assertEquals(2, window.getGraphPane().getSelectedGroup().size());
			assertEquals("save D", done.get(4));
		});
	}

	/** @return whether the choice was on. @param button null to look only */
	private boolean choose(NetworkController controller, boolean picture, String choice, String button) {
		PrintChoice dialog = new PrintChoice(frame, window, controller, picture,
				ResourceController.newInstance().getBundle(GuiResources.class.getName()));
		boolean on = named(dialog.getContentPane(), choice).isEnabled();
		SwingUtilities.invokeLater(() -> {
			named(dialog.getContentPane(), choice).doClick(0);
			named(dialog.getContentPane(), button == null ? "cancel" : button).doClick(0);
		});
		dialog.ask();
		return on;
	}

	/** The zoom, the selection and the focus are only on the screen. */
	@Test
	public void aPictureHasOnlyTheNetwork() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			canvas.setSelectedNode(null);
			BufferedImage plain = paint(canvas.getPicture());
			canvas.selectAll();
			assertTrue("the selection", same(plain, paint(canvas.getPicture())));
			canvas.setZoom(2);
			frame.validate();
			assertTrue("the zoom", same(plain, paint(canvas.getPicture())));
			canvas.setZoom(0.5);
			frame.validate();
			assertTrue("a small zoom", same(plain, paint(canvas.getPicture())));
		});
	}

	/** An update that fails says why. */
	@Test
	public void aFailedUpdateSaysWhy() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		List<String> messages = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(title + ": " + message));
			beliefs().failed(new IllegalStateException("too large"));
		});
		assertEquals(Arrays.asList((isPortuguese() ? "Erro" : "Error") + ": too large"), messages);
	}

	/** Another algorithm compiles on a thread of its own. What was counted counts again, and what waited waits. */
	/** With <i>Update while I work</i> off, a line with <i>Update</i> stands above the cards, which are faded (#3001). */
	@Test
	public void oldBeliefsSayItFadeAndUpdate() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		int[] fresh = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(find(window, "updateLine").isVisible());
			fresh[0] = lookOf(window.getBeliefs().getCanvas());
		});
		click("S", 0);
		click("S", 0); // taken back: nothing waits
		EdtTestSupport.runOnEdt(() -> assertFalse(find(window, "updateLine").isVisible()));
		click("S", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(find(window, "updateLine").isVisible());
			assertEquals("none is counted", word("beliefsNotCounted"), updateLine());
			JButton update = (JButton) find(window, "updateHere");
			assertEquals(word("updateNow"), update.getText());
			assertTrue(find(window, "updateKeys").isVisible());
			assertTrue("faded", lookOf(window.getBeliefs().getCanvas()) != fresh[0]);
			assertEquals("!", ((JLabel) find(window, "updateMark")).getText());
			update.requestFocusInWindow();
		});
		await(() -> find(window, "updateHere").isFocusOwner());
		EdtTestSupport.runOnEdt(() -> ((JButton) find(window, "updateHere")).doClick(0));
		await(() -> !beliefs().getUpdates().isOutOfDate() && beliefs().getCanvas().isFocusOwner());
		EdtTestSupport.runOnEdt(() -> assertFalse(find(window, "updateLine").isVisible()));
		click("X", 0); // one counted, one waiting
		EdtTestSupport.runOnEdt(() -> assertEquals(word("detailsOld"), updateLine()));
	}

	/** While a slow update runs, the wait says so, and the line with <i>Update</i> is gone (#3001). */
	@Test
	public void theUpdateLineGoesWhileASlowUpdateRuns() throws Throwable {
		open(load(ASIA));
		Sampler sampler = sample();
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("X", 0);
		sampler.milliseconds = 1500;
		EdtTestSupport.runOnEdt(() -> {
			window.validate();
			Component text = find(window, "updateLineText"), button = find(window, "updateHere");
			int middle = SwingUtilities.convertPoint(text, 0, text.getHeight() / 2, window).y;
			assertEquals("level with the button", SwingUtilities.convertPoint(button, 0, button.getHeight() / 2, window).y, middle, 1);
			button.requestFocusInWindow();
		});
		await(() -> find(window, "updateHere").isFocusOwner());
		EdtTestSupport.runOnEdt(() -> ((JButton) find(window, "updateHere")).doClick(0));
		await(() -> beliefs().getUpdates().isRunning() && !find(window, "updateLine").isVisible());
		assertTrue("the old cards stay faded", beliefs().getCanvas().isOutOfDate());
		await(() -> !beliefs().getUpdates().isRunning() && beliefs().getCanvas().isFocusOwner());
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(find(window, "updateLine").isVisible());
			assertFalse(beliefs().getCanvas().isOutOfDate());
		});
	}

	/** An observation that can't be true with the others changes nothing, and the status line says why (#3001). */
	@Test
	public void anImpossibleObservationChangesNothingAndSaysWhy() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("L", 0);
		float before = belief("B", 0);
		click("E", 1); // E is yes whenever L is
		EdtTestSupport.runOnEdt(() -> {
			assertSaid("refusedImpossible");
			assertEquals(1, observed().size());
			assertFalse(node("E").hasEvidence());
			assertEquals(before, belief("B", 0), 0);
		});
	}

	/**
	 * Why something wasn't added also stands in a line above the canvas. It goes with its &times;, Esc, another selected node and the next
	 * observation; and the second click of a double-click lands on nothing (#3001).
	 */
	@Test
	public void aRefusalHasALineAboveTheCanvas() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("L", 0);
		click("E", 1, 2, 0); // E is yes whenever L is
		Container line = (Container) find(beliefs(), "beliefsRefusal");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(line.isVisible());
			assertEquals(window.getStatus().getText().split(" \u00b7 ")[0], line.getAccessibleContext().getAccessibleName());
			assertEquals("the second click observed nothing", 1, observed().size());
			named(line, "beliefsRefusalClose").doClick(0);
			assertFalse(line.isVisible());
		});
		click("E", 1);
		click("A", -1);
		EdtTestSupport.runOnEdt(() -> assertFalse("another node", line.isVisible()));
		click("E", 1);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(line.isVisible());
			javax.swing.Action escape = beliefs().getActionMap().get("hideNotice");
			assertTrue(escape.isEnabled());
			escape.actionPerformed(null);
			assertFalse(line.isVisible());
			assertFalse(escape.isEnabled());
		});
		click("E", 1);
		click("S", 0);
		EdtTestSupport.runOnEdt(() -> assertFalse("the next observation", line.isVisible()));

	}

	/** Every observation that is left out is named: at most five, and the tooltip has them all (#3001). */
	@Test
	public void everyObservationLeftOutIsNamed() throws Throwable {
		open(star(7, i -> new float[] {1, 0, 0, 1})); // each report says what T is
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("T", 0);
		click("R0", 1);
		click("R1", 1);
		update();
		Container line = (Container) find(beliefs(), "beliefsRefusal");
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(MessageFormat.format(GuiWords.of("refusedSeveralImpossible"), 2,
					refusedState("R0") + ", " + refusedState("R1")), line.getAccessibleContext().getAccessibleName());
			assertTrue(window.getStatus().getText().startsWith(line.getAccessibleContext().getAccessibleName()));
			assertEquals(1, observed().size());
		});
		for (int i = 0; i < 7; i++) {
			click("R" + i, 1);
		}
		update();
		EdtTestSupport.runOnEdt(() -> {
			String said = line.getAccessibleContext().getAccessibleName();
			assertTrue(said, said.contains(refusedState("R4") + " " + MessageFormat.format(GuiWords.of("refusedAndMore"), 2)));
			assertFalse(said, said.contains(refusedState("R5")));
			String all = ((JComponent) find(line, "beliefsRefusalText")).getToolTipText();
			assertTrue(all, all.contains(refusedState("R6")));
		});
	}

	private void update() throws Throwable {
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.settle();
	}

	private String refusedState(String node) {
		return MessageFormat.format(GuiWords.of("refusedState"), nameOf(node), "n");
	}

	/** From 10 states on, a field filters the bars and the answers; what is chosen stays, and another node empties it (#3001). */
	@Test
	public void manyStatesHaveAFilter() throws Throwable {
		ProbabilisticNetwork network = new ProbabilisticNetwork("many");
		String[] names = {"Pump", "Valve", "Pipe", "Tank", "Seal", "Motor", "Fan", "Belt", "Gear", "Fuse"};
		for (String name : new String[] {"Fault", "Few"}) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			int states = name.equals("Fault") ? names.length : 9;
			for (int i = 0; i < states; i++) {
				node.appendState(names[i]);
			}
			node.getProbabilityFunction().addVariable(node);
			node.setPosition(name.equals("Fault") ? 100 : 400, 100);
			network.addNode(node);
			for (int i = 0; i < states; i++) {
				node.getProbabilityFunction().setValue(i, 1f / states);
			}
		}
		open(network);
		seeBeliefs();
		click("Few", -1);
		EdtTestSupport.runOnEdt(() -> assertFalse("9 states", stateFilter().getParent().isVisible()));
		click("Fault", -1);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(stateFilter().getParent().isVisible());
			named(beliefs().getDetails(), "knowState1").doClick(0); // Valve
		});
		EdtTestSupport.runOnEdt(() -> stateFilter().setText("p"));
		Component bars = find(beliefs().getDetails(), "beliefBars");
		int row = bars.getPreferredSize().height;
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("after an observation it stays", "p", stateFilter().getText());
			assertTrue(named(beliefs().getDetails(), "knowState0").isVisible()); // Pump
			assertTrue("what is chosen stays", named(beliefs().getDetails(), "knowState1").isVisible());
			assertFalse(named(beliefs().getDetails(), "knowState3").isVisible()); // Tank
			assertTrue(named(beliefs().getDetails(), "knowNothing").isVisible());
			assertTrue(named(beliefs().getDetails(), "knowUncertain").isVisible());
			stateFilter().setText("pump");
			assertEquals("one bar of the two", row / 2, bars.getPreferredSize().height);
			AbstractButton valve = named(beliefs().getDetails(), "knowState1");
			stateFilter().setText("pu"); // Pipe and what follows are away: below Valve, which is chosen, comes Uncertain evidence
			valve.requestFocusInWindow();
		});
		await(() -> named(beliefs().getDetails(), "knowState1").isFocusOwner());
		EdtTestSupport.runOnEdt(() -> named(beliefs().getDetails(), "knowState1").getActionMap().get("choice1").actionPerformed(null));
		await(() -> named(beliefs().getDetails(), "knowUncertain").isFocusOwner());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(details().contains(GuiWords.of("detailsBefore")));
			stateFilter().setText("zzz");
			assertFalse(bars.getParent().isVisible());
			assertTrue(find(beliefs().getDetails(), "noState").getParent().isVisible());
			assertFalse("no line about bars that aren't there", details().contains(GuiWords.of("detailsBefore")));
		});
		click("Few", -1);
		click("Fault", -1);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("", stateFilter().getText());
			assertTrue(bars.getParent().isVisible());
			assertTrue(named(beliefs().getDetails(), "knowState3").isVisible());
		});
	}

	private JTextField stateFilter() {
		return (JTextField) find(beliefs().getDetails(), "filterStates");
	}

	/** A state can show 0 and still be possible: it can be observed (#3001, #2923). */
	@Test
	public void aPossibleStateThatShowsZeroCanBeObserved() throws Throwable {
		open(star(23, i -> new float[] {.99f, .01f, .01f, .99f}));
		seeBeliefs();
		for (int i = 0; i < 23; i++) {
			click("R" + i, 0);
		}
		assertEquals("shows 0", 0, belief("T", 1), 0);
		click("T", 1);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getStatus().getText(), observed().containsKey(node("T")));
			assertEquals(1, belief("T", 1), 0);
		});
	}

	/** Possible, but too improbable to calculate: its own words, never that it can't be true (#3001). */
	@Test
	public void aTooUnlikelyObservationSaysSoInItsOwnWords() throws Throwable {
		open(star(20, i -> i < 10 ? new float[] {.98f, .02f, 1e-38f, 1} : new float[] {1e-38f, 1, .98f, .02f}));
		seeBeliefs();
		// the repeat in double precision settles any network this small, so it is made to run out of memory
		Field hook = Class.forName("unbbayes.prs.bn.LogPropagation").getDeclaredField("beforeWriting");
		hook.setAccessible(true);
		hook.set(null, (Runnable) () -> {
			throw new OutOfMemoryError("test");
		});
		try {
			String refused = null;
			for (int i = 0; i < 20 && refused == null; i++) { // reports that pull both ways, until one can't be calculated
				String name = "R" + i;
				click(name, 0);
				refused = node(name).hasEvidence() ? null : name;
			}
			assertNotNull(refused);
			EdtTestSupport.runOnEdt(() -> assertSaid("refusedTooUnlikely"));
		} finally {
			hook.set(null, null);
		}
	}

	private void assertSaid(String key) {
		String sentence = word(key, "|");
		String status = window.getStatus().getText();
		assertTrue(status, status.contains(sentence.substring(sentence.indexOf('|') + 1)));
	}

	/** @return a network with one cause, <i>T</i>, and so many reports of it, each with its table */
	private static ProbabilisticNetwork star(int reports, IntFunction<float[]> tables) throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("star");
		ProbabilisticNode cause = report(network, "T", null, .5f, .5f);
		for (int i = 0; i < reports; i++) {
			report(network, "R" + i, cause, tables.apply(i));
		}
		return network;
	}

	private static ProbabilisticNode report(ProbabilisticNetwork network, String name, ProbabilisticNode cause,
			float... cells) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("y");
		node.appendState("n");
		node.getProbabilityFunction().addVariable(node);
		node.setPosition(100 + 40 * network.getNodes().size(), cause == null ? 100 : 300);
		network.addNode(node);
		if (cause != null) {
			network.addEdge(new Edge(cause, node));
		}
		for (int i = 0; i < cells.length; i++) {
			node.getProbabilityFunction().setValue(i, cells[i]);
		}
		return node;
	}

	/** <i>Update a copy</i> updates a copy, and leaves this network and its waiting evidence as they were (#3001). */
	@Test
	public void updateACopyLeavesTheNetworkAsItWas() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		switchToChanging(new Changing());
		click("X", 0);
		List<NetworkWindow> before = networkWindows();
		EdtTestSupport.runOnEdt(() -> {
			window.validate();
			assertTrue("the blue button is at the right end", find(window, "updateHere").getX() < find(window, "updateCopy").getX());
			((JButton) find(window, "updateCopy")).doClick(0);
		});
		await(() -> networkWindows().size() == before.size() + 1
				&& networkWindows().stream().anyMatch(w -> !before.contains(w) && w.getSingleEntityNetwork().getNode("X") == null));
		EdtTestSupport.runOnEdt(() -> {
			assertNotNull(node("X"));
			assertEquals(1, observed().size());
			assertTrue(beliefs().getUpdates().isOutOfDate());
		});
	}

	/** <i>Open a copy</i> takes what waits for such an update along (#3001). */
	@Test
	public void aCopyHasTheEvidenceThatWaits() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		switchToChanging(new Changing());
		click("X", 0);
		NetworkWindow[] copy = new NetworkWindow[1];
		EdtTestSupport.runOnEdt(() -> copy[0] = window.getUnbbayesFrame().openCopy(window));
		await(() -> !copy[0].isCompiling() && copy[0].getBeliefs() != null
				&& copy[0].getBeliefs().getUpdates().getObservations().size() == 1);
	}

	/** Evidence that can't all be true: no copy stays, and this window says why (#3001). */
	@Test
	public void anImpossibleUpdateOfACopyOpensNone() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		switchToChanging(new Changing());
		click("L", 0);
		click("E", 1);
		List<NetworkWindow> before = networkWindows();
		EdtTestSupport.runOnEdt(() -> ((JButton) find(window, "updateCopy")).doClick(0));
		await(() -> word("updateImpossible").equals(window.getStatus().getText()));
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(before, networkWindows());
			assertEquals(2, observed().size());
		});
	}

	/** A copy that doesn't compile isn't updated, and doesn't stay. */
	@Test
	public void aCopyThatDoesNotCompileIsNotUpdated() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		Changing algorithm = switchToChanging(new Changing());
		click("L", 0);
		List<NetworkWindow> before = networkWindows();
		List<String> messages = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			Changing.failNextCompile = true;
			((JButton) find(window, "updateCopy")).doClick(0);
			List<NetworkWindow> copies = networkWindows();
			copies.removeAll(before);
			copies.get(0).getController().getSENController().setErrorReporter((title, message) -> messages.add(message));
		});
		await(() -> word("updateCopyNotPossible").equals(window.getStatus().getText()));
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.singletonList("not this network"), messages);
			assertEquals(before, networkWindows());
			assertEquals(1, observed().size());
			assertEquals(0, algorithm.updates);
		});
	}

	/** Absorption is built on the algorithm of the most probable explanation, and gives probabilities all the same. */
	@Test
	public void anAlgorithmThatChangesTheNetworkIsNoExplanation() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		Changing absorption = new Changing();
		absorption.unnormalized = true;
		switchToChanging(absorption);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(beliefs().isOpen());
			assertNotNull(find(window, "updateCopy"));
		});
	}

	private List<NetworkWindow> networkWindows() {
		return Arrays.stream(window.getUnbbayesFrame().getDesktop().getAllFrames()).filter(NetworkWindow.class::isInstance)
				.map(NetworkWindow.class::cast).collect(Collectors.toList());
	}

	@Test
	public void anotherAlgorithmFromBeliefs() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		float[] cancer = {belief("L", 0)};
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("S", 1);
		boolean[] onEventThread = {true};
		CountDownLatch ends = new CountDownLatch(1);
		JunctionTreeAlgorithm wanted = new JunctionTreeAlgorithm() {
			@Override
			public void run() {
				onEventThread[0] = SwingUtilities.isEventDispatchThread();
				if (!onEventThread[0]) {
					hold(ends);
				}
				super.run();
			}

			@Override
			public boolean takesNewProbabilities() {
				return true; // so it has no cards
			}
		};
		EdtTestSupport.runOnEdt(() -> {
			int cards = lookOf(beliefs().getCanvas());
			beliefs().setInferenceAlgorithm(wanted);
			assertTrue("the window takes no input", window.isCompiling());
			window.showWait(BeliefUpdates.Wait.CANVAS);
			assertTrue("Beliefs stays in the place of Model", beliefs().isShowing() && !window.getJspGraph().isShowing());
			assertTrue("faded", lookOf(beliefs().getCanvas()) != cards);
		});
		ends.countDown();
		await(() -> !window.isCompiling());
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(onEventThread[0]);
			assertSame(wanted, window.getController().getInferenceAlgorithm());
			assertFalse("an algorithm without cards shows as today", beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
			assertEquals(0, node("X").getEvidence());
			assertEquals("it waits in its node", 1, node("S").getEvidence());
			assertEquals("and isn't counted", cancer[0], node("L").getMarginalAt(0), 1e-5);
		});
	}

	/** The algorithm from before stays, with its beliefs, and a message says why. */
	@Test
	public void anAlgorithmThatCannotCompileLeavesBeliefsAsTheyWere() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		float cancer = belief("L", 0);
		Map<TreeVariable, Observation> observed = observed();
		List<String> messages = new ArrayList<String>();
		Object before = window.getController().getInferenceAlgorithm();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message));
			beliefs().setInferenceAlgorithm(new JunctionTreeAlgorithm() {
				@Override
				public void run() {
					throw new IllegalStateException("not this network");
				}
			});
		});
		await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Collections.singletonList("not this network"), messages);
			assertSame(before, window.getController().getInferenceAlgorithm());
			assertTrue(beliefs().isOpen());
			assertTrue(beliefs().isShowing());
			assertEquals(observed, observed());
			assertEquals(cancer, belief("L", 0), 1e-5);
			beliefs().getSteps().undo();
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertTrue("Undo still takes back what was observed before", observed().isEmpty());
	}

	/** An algorithm may have changed the network when it compiled it (#54): it puts it back before the next one gets it. */
	@Test
	public void theAlgorithmOfBeforePutsTheNetworkBack() throws Throwable {
		List<String> told = Collections.synchronizedList(new ArrayList<String>());
		class Recording extends JunctionTreeAlgorithm {
			private final String name;
			private final boolean fails;

			Recording(String name, boolean fails) {
				this.name = name;
				this.fails = fails;
			}

			@Override
			public void run() {
				told.add(name + " compiles");
				if (fails) {
					throw new IllegalStateException("not this network");
				}
				super.run();
			}

			@Override
			public void returnToEditing() {
				told.add(name + (window.getController().getInferenceAlgorithm() == this ? " puts it back" : " isn't in use"));
			}
		}
		open(load(ASIA));
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setErrorReporter((title, message) -> { });
			window.getController().setInferenceAlgorithm(new Recording("first", false));
		});
		seeBeliefs();
		for (boolean fails : new boolean[] {false, true}) {
			told.clear();
			EdtTestSupport.runOnEdt(() -> window.getController().getSENController().changeInferenceAlgorithm(new Recording("next", fails),
					Collections.<TreeVariable, Observation>emptyMap()));
			await(() -> !window.isCompiling());
			if (!fails) {
				assertEquals(Arrays.asList("first puts it back", "next compiles"), told);
			} else { // the second one is the "next" of the round before
				assertEquals(Arrays.asList("next puts it back", "next compiles", "next puts it back", "next puts it back", "next compiles"), told);
			}
		}
	}

	/** New probabilities instead of likelihoods are a setting of the same object. The cards don't show them yet. */
	@Test
	public void otherSettingsFromTheOptions() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			SwingUtilities.invokeLater(() -> {
				for (java.awt.Window each : java.awt.Window.getWindows()) {
					if (each instanceof OptionsDialog && each.isShowing()) {
						Container content = ((OptionsDialog) each).getContentPane();
						String soft = ResourceController.newInstance().getBundle(GuiResources.class.getName()).getString("optionsSoftEvidence");
						press(content, soft);
						named(content, "ok").doClick(0);
						each.dispose();
					}
				}
			});
			named(more(), "moreOptions").doClick(0);
			assertTrue(window.isCompiling());
		});
		await(() -> !window.isCompiling());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().getInferenceAlgorithm().takesNewProbabilities());
			assertTrue(window.isCompiled());
			assertFalse(beliefs().isOpen());
			assertEquals(0, node("X").getEvidence());
		});
	}

	private static void press(Container in, String text) {
		for (Component each : in.getComponents()) {
			if (each instanceof AbstractButton && text.equals(((AbstractButton) each).getText())) {
				((AbstractButton) each).doClick(0);
			} else if (each instanceof Container) {
				press((Container) each, text);
			}
		}
	}

	/** D14: showing the cards changes neither the drawing nor the network. */
	@Test
	public void theNetworkStaysAsItWas() throws Throwable {
		ProbabilisticNetwork network = load("examples/bn/net/alarm.net");
		open(network);
		Map<String, String> before = places(network);
		seeBeliefs();
		String first = network.getNodes().get(0).getName();
		click(first, 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(1, observed().size());
			assertEquals(before, places(network));
			window.changeToPNEditionPane();
			assertEquals(before, places(network));
			assertFalse(window.hasUnsavedChanges());
		});
	}

	// ---- observing

	/** The numbers of UnBBayes 4.50.0. */
	@Test
	public void asiaWithThreeObservations() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		click("X", 0);
		click("D", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(3, observed().size());
			assertEquals(0.702, belief("S", 0), 0.0005);
			assertEquals(0.392, belief("T", 0), 0.0005);
			assertEquals(0.444, belief("L", 0), 0.0005);
			assertEquals(0.629, belief("B", 0), 0.0005);
			assertEquals(0.814, belief("E", 0), 0.0005);
			assertTrue(named(window, "clearEvidence").isEnabled());
			assertTrue("the tree goes along", window.getEvidenceTree().hasEvidence(node("A")));
			named(window, "clearEvidence").doClick(0);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(observed().isEmpty());
			assertEquals(0.5, belief("S", 0), 1e-6);
		});
	}

	@Test
	public void aDoubleClickCountsAsOneClick() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0, 2, 0);
		assertEquals(Collections.singletonMap(node("A"), Observation.is(0)), observed());
		click("A", 0);
		assertTrue("another click takes it back", observed().isEmpty());
	}

	@Test
	public void theMenuKeyAndADoubleClickSayNotThisState() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0, 1, Shortcuts.menuMask());
		assertTrue("one click does nothing", observed().isEmpty());
		assertNull(beliefs().getCanvas().getSelectedNode());
		click("A", 0, 2, Shortcuts.menuMask());
		assertEquals(Collections.singletonMap(node("A"), Observation.isNot(0)), observed());
		assertEquals(0, belief("A", 0), 1e-6);
		click("A", 0, 2, Shortcuts.menuMask());
		assertTrue(observed().isEmpty());
	}

	private void press(int key, int modifiers) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			PNCompilationPane pane = window.getNetWindowCompilation();
			Object action = pane.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(Shortcuts.menuKey(key, modifiers));
			pane.getActionMap().get(action).actionPerformed(null);
		});
		await(() -> !beliefs().getUpdates().isRunning());
	}

	@Test
	public void theKeysClearEvidence() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		click("X", 0);
		press(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK);
		assertEquals("no node is selected", 2, observed().size());
		click("X", -1); // its title
		assertSame(node("X"), beliefs().getCanvas().getSelectedNode());
		assertTrue(beliefs().getPanel().isVisible());
		press(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK);
		assertEquals(Collections.singleton(node("A")), observed().keySet());
		press(KeyEvent.VK_R, 0);
		assertTrue(observed().isEmpty());
	}

	@Test
	public void observationsWaitWhenTheUserWantsIt() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("A", 0);
		assertEquals(0.01, belief("A", 0), 1e-6);
		String waits = window.getStatus().getText();
		assertFalse("the line above the cards says it", waits.contains(GuiWords.of("beliefsNotCounted")));
		EdtTestSupport.runOnEdt(() -> assertEquals(word("detailsOld").equals(updateLine()) ? word("detailsOld") : word("beliefsNotCounted"),
				updateLine()));
		press(KeyEvent.VK_ENTER, 0);
		assertEquals(1, belief("A", 0), 1e-6);
		click("X", 0);
		click("X", 0);
		assertEquals("a second click takes back what waits", Collections.singleton(node("A")), observed().keySet());
	}

	@Test
	public void whatCannotBeTrueIsNotAdded() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("T", 0);
		click("E", 1);
		assertEquals(Collections.singleton(node("T")), observed().keySet());
		assertEquals(1, belief("E", 0), 1e-6);
		String status = window.getStatus().getText();
		assertTrue(status, status.contains("\u201c" + node("E").getStateAt(1) + "\u201d"));
		assertTrue(status, status.endsWith(isPortuguese() ? "Não foi adicionado." : "It wasn't added."));
	}

	/** What the last action did, and then how it was calculated (#3446 was about the Portuguese words). */
	@Test
	public void theStatusLineSaysWhatTheLastActionDid() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		boolean pt = isPortuguese();
		String name = node("X").getDescription(), yes = "\u201c" + node("X").getStateAt(0) + "\u201d";
		String observed = (pt ? "Observado: " : "Observed: ") + name + " = " + yes;
		click("X", 0);
		assertSaid(observed, true);
		click("X", 0);
		assertSaid(pt ? "Desfeito: " + name : "Taken back: " + name, true);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		assertSaid((pt ? "Desfeito: " : "Undone: ") + window.getGraphPane().getUndoManager().getRedoPresentationName().replaceFirst("^\\S+ ", ""), true);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().redo());
		assertSaid(observed, true);
		EdtTestSupport.runOnEdt(() -> named(window, "clearEvidence").doClick(0));
		assertSaid(pt ? "Todas as evid\u00eancias foram retiradas" : "All evidence was cleared", true);
	}

	/** Coming back to Beliefs isn't an observation, but a step that is undone in Model is said when Beliefs opens for it. */
	@Test
	public void theStatusLineForgetsTheStepInModel() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		seeBeliefs();
		String status = window.getStatus().getText();
		assertFalse(status, status.contains("X"));
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		await(() -> window.isCompiled() && !window.isCompiling() && !beliefs().getUpdates().isRunning()); // it compiles on its own thread
		assertTrue(beliefs().isOpen());
		status = window.getStatus().getText();
		assertTrue(status, status.startsWith(isPortuguese() ? "Desfeito: " : "Undone: "));
	}

	@Test
	public void theTimeHasTheDecimalsThatCount() {
		assertEquals("<0.01", NetworkBeliefs.secondsText(0.0004, Locale.ENGLISH));
		assertEquals("0.02", NetworkBeliefs.secondsText(0.02, Locale.ENGLISH));
		assertEquals("9.99", NetworkBeliefs.secondsText(9.99, Locale.ENGLISH));
		assertEquals("10.0", NetworkBeliefs.secondsText(9.996, Locale.ENGLISH));
		assertEquals("0,02", NetworkBeliefs.secondsText(0.02, new Locale("pt")));
	}

	/** @return the node's name as the status line has it */
	private String saidName(String node) {
		return saidName(node, node(node));
	}

	private static String saidName(String name, Node node) {
		return NamesPreference.isFull() ? NamesPreference.fullNameOf(node) : name;
	}

	/** The status line begins with the sentence of the last action, in the language of the run. */
	private void assertStatus(String english, String portuguese) throws Throwable {
		runQueued();
		String status = window.getStatus().getText(), said = isPortuguese() ? portuguese : english;
		assertTrue(status + " / " + said, status.equals(said) || status.startsWith(said + " \u00b7 "));
	}

	/** @param calculated whether the calculation and its time follow */
	private void assertSaid(String what, boolean calculated) throws Throwable {
		runQueued();
		String status = window.getStatus().getText();
		String how = isPortuguese() ? "\u00e1rvore de jun\u00e7\u00e3o, <?\\d+,\\d+ s" : "junction tree, <?\\d+\\.\\d+ s";
		assertTrue(status, status.matches(java.util.regex.Pattern.quote(what) + (calculated ? " \u00b7 " + how : "")));
	}

	/** The network compiles for long: the status line says so, then a box on the canvas, and the message of the end comes after it. */
	@Test
	public void aLongCompileIsSaid() throws Throwable {
		open(load(ASIA));
		String compiling = isPortuguese() ? "Compilando\u2026" : "Compiling\u2026";
		int[] before = new int[1];
		EdtTestSupport.runOnEdt(() -> {
			before[0] = lookOf(window.getGraphPane());
			window.getGraphPane().add(new JLabel()); // drawing the network again looks whether it is empty
			window.setCompiling(true);
			assertNull("not at once", findNamed(window, "statusBar"));
		});
		runQueued();
		assertFalse(named(window, "seeBeliefs").isEnabled());
		await(() -> findNamed(window, "statusBar") != null); // after 0.2 seconds
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(compiling, lineOf(window).getText());
			assertNull(findNamed(window, "waitBox"));
			window.showWait(BeliefUpdates.Wait.CANVAS); // what comes after 1 second
			JComponent box = (JComponent) findNamed(window, "waitBox");
			Rectangle on = SwingUtilities.convertRectangle(box.getParent(), box.getBounds(), window);
			Component canvas = SwingUtilities.getAncestorOfClass(JScrollPane.class, window.getGraphPane());
			Rectangle over = SwingUtilities.convertRectangle(canvas.getParent(), canvas.getBounds(), window);
			assertTrue(over + " " + on, over.contains(on));
			assertEquals("in the middle", over.getCenterX(), on.getCenterX(), 1);
			assertEquals("in the middle", over.getCenterY(), on.getCenterY(), 1);
			assertEquals(isPortuguese() ? "1 segundo at\u00e9 agora. Cren\u00e7as abre quando terminar." : "1 second so far. Beliefs opens when it's done.",
					((JLabel) findNamed(window, "waitTime")).getText());
			assertTrue(window.getWait().getTimeText(8).startsWith(isPortuguese() ? "8 segundos" : "8 seconds"));
			assertTrue("the network is faded", lookOf(window.getGraphPane()) != before[0]);
			window.setStatus("the end");
			assertEquals("it still runs", compiling, lineOf(window).getText());
			window.setCompiling(false);
			assertEquals("the end", lineOf(window).getText());
			assertTrue(named(window, "seeBeliefs").isEnabled());
			assertNull(findNamed(window, "statusBar"));
			assertNull(findNamed(window, "waitBox"));
			assertEquals(before[0], lookOf(window.getGraphPane()));
			window.showWait(BeliefUpdates.Wait.CANVAS);
			assertNull("nothing runs", findNamed(window, "waitBox"));
		});
	}

	/** <i>Model</i> stays, faded, while a network compiles, and also if it can't be compiled: <i>Beliefs</i> is never empty. */
	@Test
	public void modelStaysUntilTheBeliefsAreThere() throws Throwable {
		open(load(ASIA));
		CountDownLatch[] ends = {new CountDownLatch(1)};
		boolean[] fails = {true};
		List<String> messages = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeAlgorithm slow = new JunctionTreeAlgorithm() {
				@Override
				public void run() {
					hold(ends[0]);
					if (fails[0]) {
						throw new IllegalStateException("not this network");
					}
					super.run();
				}
			};
			slow.setNetwork(window.getSingleEntityNetwork());
			window.getController().setInferenceAlgorithm(slow);
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message));
		});
		for (int attempt = 0; attempt < 2; attempt++) {
			fails[0] = attempt == 0;
			ends[0] = new CountDownLatch(1);
			EdtTestSupport.runOnEdt(() -> {
				int model = lookOf(window.getGraphPane());
				named(window, "seeBeliefs").doClick(0);
				window.showWait(BeliefUpdates.Wait.CANVAS); // what comes after 1 second
				assertTrue("Model stays", window.getJspGraph().isShowing() && !beliefs().isShowing());
				assertTrue("faded", lookOf(window.getGraphPane()) != model);
			});
			ends[0].countDown();
			await(() -> !window.isCompiling() && !beliefs().getUpdates().isRunning());
			EdtTestSupport.runOnEdt(() -> {
				assertEquals(!fails[0], window.isCompiled());
				assertEquals(!fails[0], beliefs().isShowing());
				assertEquals(fails[0], window.getJspGraph().isShowing());
				assertEquals(Collections.singletonList("not this network"), messages);
			});
		}
	}

	private static void hold(CountDownLatch until) {
		try {
			assertTrue(until.await(60, TimeUnit.SECONDS));
		} catch (InterruptedException e) {
			throw new IllegalStateException(e);
		}
	}

	/** An update for long looks the same, over the old numbers, also those beside the canvas. */
	@Test
	public void aLongUpdateIsSaid() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		runQueued();
		EdtTestSupport.runOnEdt(() -> {
			String said = window.getStatus().getText();
			int list = lookOf(beliefs().getList()), panel = lookOf(beliefs().getPanel()), cards = lookOf(beliefs().getCanvas());
			beliefs().setClosedToInput(true);
			beliefs().showWait(BeliefUpdates.Wait.STATUS_LINE);
			assertEquals(isPortuguese() ? "Atualizando\u2026" : "Updating\u2026", lineOf(beliefs()).getText());
			assertTrue("the list is faded", lookOf(beliefs().getList()) != list);
			beliefs().showWait(BeliefUpdates.Wait.CANVAS);
			assertTrue("and the panel", beliefs().getPanel().isShowing() && lookOf(beliefs().getPanel()) != panel);
			assertTrue("and the cards", lookOf(beliefs().getCanvas()) != cards);
			assertEquals(isPortuguese() ? "1 segundo at\u00e9 agora." : "1 second so far.", ((JLabel) findNamed(window, "waitTime")).getText());
			beliefs().showWait(BeliefUpdates.Wait.NONE);
			beliefs().setClosedToInput(false);
			assertEquals("an update that failed says nothing new", said, lineOf(beliefs()).getText());
			assertEquals(list, lookOf(beliefs().getList()));
			window.setCompiling(true); // as for an edit while Beliefs is open
			window.showWait(BeliefUpdates.Wait.CANVAS);
			assertTrue("Beliefs stays", beliefs().isShowing() && !window.getJspGraph().isShowing());
			assertTrue("faded in the same way", lookOf(beliefs().getCanvas()) != cards && lookOf(beliefs().getList()) != list
					&& lookOf(beliefs().getPanel()) != panel);
			window.setCompiling(false);
		});
	}

	/** Today's window has only the wait cursor. */
	@Test
	public void todaysWindowSaysNothingWhileItCompiles() throws Throwable {
		open("classic", new FlatLightLaf(), load(ASIA));
		EdtTestSupport.runOnEdt(() -> {
			window.setCompiling(true);
			window.showWait(BeliefUpdates.Wait.CANVAS);
			assertNull(window.getWait());
			assertNull(findNamed(window, "waitBox"));
			window.setCompiling(false);
		});
	}

	/** For the pull request, next to the page's picture 36. */
	@Test
	public void picturesOfAWait() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
				window.setCompiling(true);
				window.showWait(BeliefUpdates.Wait.CANVAS);
			});
			picture(look, "compiling-");
			EdtTestSupport.runOnEdt(() -> window.setCompiling(false));
			seeBeliefs();
			click("X", 0);
			EdtTestSupport.runOnEdt(() -> {
				beliefs().choose(node("L"));
				beliefs().setClosedToInput(true);
				beliefs().showWait(BeliefUpdates.Wait.CANVAS);
			});
			picture(look, "updating-");
			EdtTestSupport.runOnEdt(() -> beliefs().setClosedToInput(false));
			picture(look, "observed-");
		}
	}

	/** @return a number for the picture of a part of the window: the same one as long as it looks the same */
	private int lookOf(Component part) {
		BufferedImage image = new BufferedImage(window.getWidth(), window.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		window.printAll(g);
		g.dispose();
		Component shown = part == window.getGraphPane() ? SwingUtilities.getAncestorOfClass(JScrollPane.class, part) : part;
		Rectangle at = SwingUtilities.convertRectangle(shown.getParent(), shown.getBounds(), window);
		int sum = 0;
		for (int x = 0; x < at.width; x++) {
			for (int y = 0; y < at.height; y++) {
				sum = 31 * sum + image.getRGB(at.x + x, at.y + y);
			}
		}
		return sum;
	}

	private static NetworkStatusLine lineOf(Container in) {
		return (NetworkStatusLine) find(SwingUtilities.getRootPane(in), part -> part instanceof NetworkStatusLine && part.isShowing());
	}

	private static Component findNamed(Container in, String name) {
		return find(in, part -> name.equals(part.getName()) && part.isShowing());
	}

	private static Component find(Container in, java.util.function.Predicate<Component> wanted) {
		for (Component part : in.getComponents()) {
			Component found = wanted.test(part) ? part : part instanceof Container ? find((Container) part, wanted) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static boolean isPortuguese() {
		return Locale.getDefault().getLanguage().equals("pt");
	}

	/** Somebody else enters evidence into the nodes, as the tree, the Assistant and plug-ins do. */
	@Test
	public void evidenceThatComesAnotherWay() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			node("A").addFinding(0);
			window.getController().getSENController().propagate();
		});
		runQueued();
		assertEquals(2, observed().size());
		assertEquals(1, belief("A", 0), 1e-6);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		assertEquals("it is a step like any other", Collections.singleton(node("X")), observed().keySet());
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().initialize());
		runQueued();
		assertTrue(observed().isEmpty());
	}

	/** Uncertain evidence lives in a node of its own once the algorithm has counted it, which is no card. */
	@Test
	public void uncertainEvidence() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			node("X").addLikeliHood(new float[] {0.8f, 0.4f});
			window.getController().getSENController().propagate();
		});
		runQueued();
		assertEquals(Collections.singleton(node("X")), observed().keySet());
		assertNotNull(observed().get(node("X")).getLikelihood());
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(2, observed().size());
			assertTrue(beliefs().isOpen());
			window.getEvidenceTree().updateTree(false); // as someone else would
		});
		runQueued();
		assertEquals("nothing new, so no step", 2, observed().size());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		assertEquals(Collections.singleton(node("X")), observed().keySet());
		EdtTestSupport.runOnEdt(() -> {
			node("S").addFinding(0);
			node("B").addFinding(0);
			window.getController().getSENController().propagate();
		});
		runQueued();
		assertEquals(3, observed().size());
		assertStatus("The evidence was changed", "As evid\u00eancias foram alteradas");
	}

	/** The numbers are those of <i>Not this state</i>, so the evidence has its name, and stays the weights that the node holds. */
	@Test
	public void weightsWithOneZeroShowAsNotThatState() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			node("X").addLikeliHood(new float[] {1, 0});
			window.evidenceEntered();
		});
		runQueued();
		Observation given = observed().get(node("X"));
		assertEquals(Collections.singletonList(1), given.getExcluded());
		assertEquals(MessageFormat.format(GuiWords.of("evidenceNot"), "no"), beliefs().getObservationText(node("X"), given));
		assertEquals(1, belief("X", 0), 1e-6);
		click("A", 0);
		runQueued();
		assertEquals(given, observed().get(node("X")));
		assertTrue("it still counts", beliefs().getUpdates().isCounted((TreeVariable) node("X")));
		assertEquals(1, belief("X", 0), 1e-6);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		runQueued();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		runQueued();
		assertTrue(observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().redo());
		runQueued();
		assertEquals("the same weights, not a finding", given, observed().get(node("X")));
		assertEquals(1, belief("X", 0), 1e-6);
	}

	/** A double-click on a state in the tree at the left. */
	private void doubleClickInTree(String node, int state) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			EvidenceTree tree = window.getEvidenceTree();
			for (int row = 0; row < tree.getRowCount(); row++) {
				if (tree.getPathForRow(row).getPathCount() == 2 && tree.nodeOfPath(tree.getPathForRow(row)) == node(node)) {
					tree.expandRow(row);
					Rectangle at = tree.getRowBounds(row + 1 + state);
					tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK,
							at.x + 5, at.y + at.height / 2, 2, false, MouseEvent.BUTTON1));
					return;
				}
			}
			throw new AssertionError(node);
		});
		runQueued();
		await(() -> !beliefs().getUpdates().isRunning());
	}

	@Test
	public void theTreeObservesToo() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		doubleClickInTree("X", 0);
		assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
		assertEquals(1, belief("X", 0), 1e-6);
		doubleClickInTree("X", 1);
		assertEquals(Collections.singletonMap(node("X"), Observation.is(1)), observed());
	}

	/** Uncertain evidence lives in a node of its own, and stays there when the tree enters a finding. */
	@Test
	public void aStateInTheTreeReplacesUncertainEvidence() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			node("X").addLikeliHood(new float[] {0.8f, 0.4f});
			window.evidenceEntered();
		});
		runQueued();
		assertNotNull(observed().get(node("X")).getLikelihood());
		doubleClickInTree("X", 0);
		assertTrue("the cards stay", beliefs().isOpen());
		assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
		assertEquals(1, belief("X", 0), 1e-6);
		assertEquals("nothing is left of the uncertain evidence", 8, window.getSingleEntityNetwork().getNodeCount());
	}

	@Test
	public void aStateInTheTreeReplacesUncertainEvidenceAlsoWhenItWaits() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			node("X").addLikeliHood(new float[] {0.8f, 0.4f});
			window.evidenceEntered();
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		doubleClickInTree("X", 0);
		assertTrue("the cards stay", beliefs().isOpen());
		assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
		press(KeyEvent.VK_ENTER, 0);
		assertEquals(1, belief("X", 0), 1e-6);
		assertTrue(beliefs().isOpen());
	}

	/** What the tree entered is an observation that waits. The network itself holds only what is counted. */
	@Test
	public void clearEvidenceAlsoClearsWhatTheTreeEnteredAndWaits() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		float before = node("X").getMarginalAt(0);
		doubleClickInTree("X", 0);
		assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
		assertFalse("not counted", node("X").hasEvidence());
		assertEquals(before, node("X").getMarginalAt(0), 0);
		press(KeyEvent.VK_R, 0);
		assertTrue(observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> window.evidenceEntered()); // the next look
		runQueued();
		assertTrue(observed().isEmpty());
		assertFalse(node("X").hasEvidence());
	}

	@Test
	public void theNodesKeepTheCountedNumbersWhenAnotherPropagates() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("S", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		float before = node("E").getMarginalAt(0);
		EdtTestSupport.runOnEdt(() -> {
			node("X").addFinding(0);
			window.getController().getSENController().propagate();
			assertTrue(node("E").getMarginalAt(0) > before);
		});
		runQueued();
		assertEquals(2, observed().size());
		assertFalse(node("X").hasEvidence());
		assertEquals(before, node("E").getMarginalAt(0), 0);
		assertEquals(before, belief("E", 0), 0);
		press(KeyEvent.VK_ENTER, 0);
		assertTrue(belief("E", 0) > before);
		assertEquals(1, belief("X", 0), 1e-6);
	}

	@Test
	public void aFindingOfTheTreeThatWasTakenBackStaysAway() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("S", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		doubleClickInTree("X", 0);
		click("X", 0);
		doubleClickInTree("A", 0);
		assertEquals(new java.util.HashSet<TreeVariable>(java.util.Arrays.asList(node("S"), node("A"))), observed().keySet());
		doubleClickInTree("X", 0);
		assertEquals("the same one again is new", 3, observed().size());
		press(KeyEvent.VK_ENTER, 0);
		assertEquals(3, observed().size());
		assertEquals(1, belief("X", 0), 1e-6);
		assertEquals(1, belief("A", 0), 1e-6);
	}

	@Test
	public void theEvidenceOfAFileShowsOnTheCards() throws Throwable {
		File file = File.createTempFile("asia", ".dne");
		try {
			new DneIO().save(file, load(ASIA));
			java.nio.charset.Charset text = java.nio.charset.StandardCharsets.ISO_8859_1;
			String written = new String(java.nio.file.Files.readAllBytes(file.toPath()), text);
			String with = written.replaceFirst("(node X \\{)", "$1\n\tevidence = #0;");
			assertFalse(written.equals(with));
			java.nio.file.Files.write(file.toPath(), with.getBytes(text));
			open(load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				window = (NetworkWindow) window.openFile(file);
				frame.addWindow(window);
				window.setVisible(true);
				frame.validate();
			});
			seeBeliefs();
			assertTrue(beliefs().isOpen());
			assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
			assertEquals(1, belief("X", 0), 1e-6);
		} finally {
			file.delete();
		}
	}

	// ---- six states and more

	private static final float[] SIX = {0.05f, 0.1f, 0.1f, 0.2f, 0.25f, 0.3f};

	private static ProbabilisticNetwork seasons() {
		ProbabilisticNetwork network = new ProbabilisticNetwork("Seasons");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Season");
		node.setPosition(100, 100);
		for (int i = 0; i < SIX.length; i++) {
			node.appendState("s" + i);
		}
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		for (int i = 0; i < SIX.length; i++) {
			table.setValue(i, SIX[i]);
		}
		network.addNode(node);
		return network;
	}

	@Test
	public void aSecondClickFindsTheStateOfTheFirst() throws Throwable {
		open(seasons());
		seeBeliefs();
		click("Season", 3); // s5, s4, s3, s1, s2
		assertEquals(Collections.singletonMap(node("Season"), Observation.is(1)), observed());
		click("Season", 3);
		assertTrue(observed().isEmpty());
	}

	@Test
	public void anObservedStateHasARowAlsoIfItWasUnlikely() throws Throwable {
		open(seasons());
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		EdtTestSupport.runOnEdt(() -> beliefs().getSteps().observe(node("Season"), Observation.is(0)));
		runQueued();
		click("Season", 4); // the last row is its own now
		assertTrue("a click there takes it back", observed().isEmpty());
	}

	@Test
	public void theLineForTheOthersSelectsTheNode() throws Throwable {
		open(seasons());
		seeBeliefs();
		click("Season", 5);
		assertTrue(observed().isEmpty());
		assertSame(node("Season"), beliefs().getCanvas().getSelectedNode());
		EdtTestSupport.runOnEdt(() -> {
			frame.validate();
			assertTrue(beliefs().getPanel().isShowing());
			assertEquals("the panel has all six states", beliefs().getBars().getPreferredSize().height, beliefs().getBars().getHeight());
		});
	}

	// ---- to Model and back, and Undo

	@Test
	public void evidenceStaysOnTheWayToModelAndBack() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		seeBeliefs();
		assertEquals(Collections.singletonMap(node("A"), Observation.is(0)), observed());
		assertEquals(1, belief("A", 0), 1e-6);
		assertEquals("the beliefs before any evidence", 0.01, beliefs().getUpdates().getBeliefsBeforeEvidence(node("A"))[0], 1e-6);
	}

	@Test
	public void theStatusLineNamesAnObservationThatAnEditDropped() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNEditionPane();
			window.getGraphPane().selectNode(node("X"));
			window.getGraphPane().deleteSelection();
		});
		seeBeliefs();
		assertEquals(Collections.singleton(node("A")), observed().keySet());
		assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith(": X"));
	}

	/** Both can happen as Beliefs opens. Neither message takes the place of the other. */
	@Test
	public void aDroppedObservationIsSaidAlsoWithARefusedOne() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNEditionPane();
			window.getGraphPane().selectNode(node("X"));
			window.getGraphPane().deleteSelection();
			PotentialTable chances = ((ProbabilisticNode) node("A")).getProbabilityFunction();
			chances.setValue(0, 0f);
			chances.setValue(1, 1f);
		});
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith(": X"));
			Container line = (Container) find(beliefs(), "beliefsRefusal");
			assertTrue(line.isVisible());
			assertTrue(((javax.swing.text.JTextComponent) find(line, "beliefsRefusalText")).getText().contains("Visit to Asia?"));
		});
	}

	/** Such as one whose update needs too large a table. */
	@Test
	public void anUnusableObservationHasTheLineToo() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().unusable((TreeVariable) node("X"), observed().get(node("X")),
				new TableTooLargeException(1L << 40)));
		EdtTestSupport.runOnEdt(() -> assertTrue(((Container) find(beliefs(), "beliefsRefusal")).isVisible()));
	}

	@Test
	public void undoGoesToWhereTheStepWasMade() throws Throwable {
		open(load(ASIA));
		int nodes = window.getSingleEntityNetwork().getNodeCount();
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectNode(node("D"));
			window.getGraphPane().deleteSelection();
		});
		seeBeliefs();
		click("A", 0);
		EditMenu menu = new EditMenu(unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName()), () -> window);
		EdtTestSupport.runOnEdt(() -> {
			window.setSelected(true);
			assertTrue(menu.canPerform(EditMenu.Command.UNDO));
			assertEquals(beliefs().getSteps().getUndoTip(), menu.nameNow(EditMenu.Command.UNDO));
			window.getGraphPane().undo();
			assertTrue(observed().isEmpty());
			assertTrue("made here, so it stays here", window.isCompiled());
			String tip = menu.nameNow(EditMenu.Command.UNDO);
			assertTrue(tip, tip.startsWith(isPortuguese() ? "Desfazer no Modelo: " : "Undo in Model: "));
			window.getGraphPane().undo();
			assertFalse("the edit was made in Model", window.isCompiled());
			assertEquals(nodes, window.getSingleEntityNetwork().getNodeCount());
			window.getGraphPane().redo();
			assertEquals(nodes - 1, window.getSingleEntityNetwork().getNodeCount());
			window.getGraphPane().redo(); // the observation
		});
		await(() -> window.isCompiled() && !window.isCompiling());
		assertEquals(Collections.singleton(node("A")), observed().keySet());
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNEditionPane();
			window.getGraphPane().undo();
		});
		await(() -> window.isCompiled() && !window.isCompiling());
		assertTrue("undone from Model, it shows Beliefs", beliefs().isOpen());
		assertTrue(observed().isEmpty());
	}

	private String zoomInTheStatusLine() {
		return statusLine(window.getNetWindowCompilation()).getValue();
	}

	private static StatusLine statusLine(Container in) {
		for (Component each : in.getComponents()) {
			StatusLine found = each instanceof StatusLine ? (StatusLine) each : each instanceof Container ? statusLine((Container) each) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void theStatusLineGivesTheZoomOfTheCards() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().getCanvas().setZoom(0.5);
			assertEquals(CanvasZoom.format(0.5), zoomInTheStatusLine());
			window.getGraphPane().setZoom(2);
			assertEquals("that of Model doesn't show", CanvasZoom.format(0.5), zoomInTheStatusLine());
			window.getController().setInferenceAlgorithm(withoutCards());
		});
		runQueued();
		EdtTestSupport.runOnEdt(() -> assertEquals("without cards", CanvasZoom.format(2), zoomInTheStatusLine()));
	}

	@Test
	public void theZoomCommandsChangeTheCanvasThatShows() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			double model = window.getGraphPane().getZoom();
			beliefs().getCanvas().setZoom(0.5);
			ZoomMenuItems.perform(ZoomMenuItems.Command.ZOOM_IN, ZoomMenuItems.canvasOf(window));
			assertTrue(beliefs().getCanvas().getZoom() > 0.5);
			assertEquals(model, window.getGraphPane().getZoom(), 0);
			window.changeToPNEditionPane();
			double cards = beliefs().getCanvas().getZoom();
			window.getGraphPane().setZoom(0.5);
			ZoomMenuItems.perform(ZoomMenuItems.Command.ACTUAL_SIZE, ZoomMenuItems.canvasOf(window));
			assertEquals(1, window.getGraphPane().getZoom(), 0);
			assertEquals(cards, beliefs().getCanvas().getZoom(), 0);
		});
	}

	// ---- the list at the left

	private NodeListPanel nodeList() {
		return beliefs().getList().getNodeList();
	}

	/** @return the names of the nodes in the list, from the top */
	private String listed() {
		StringBuilder names = new StringBuilder();
		for (int i = 0; i < nodeList().getList().getModel().getSize(); i++) {
			names.append(nodeList().getList().getModel().getElementAt(i).getName());
		}
		return names.toString();
	}

	private static List<AbstractButton> all(Container in, String name) {
		List<AbstractButton> found = new ArrayList<AbstractButton>();
		for (Component each : in.getComponents()) {
			if (name.equals(each.getName())) {
				found.add((AbstractButton) each);
			} else if (each instanceof Container) {
				found.addAll(all((Container) each, name));
			}
		}
		return found;
	}

	/** @return what a screen reader hears about the rows of <i>Evidence</i> */
	private List<String> evidence() {
		List<String> rows = new ArrayList<String>();
		for (AbstractButton each : all(beliefs().getList().getEvidence(), "nodeValue")) {
			rows.add(each.getAccessibleContext().getAccessibleName());
		}
		return rows;
	}

	private static void mouse(Component on, int id, Point at, int count, int modifiers, boolean popup) {
		boolean right = popup;
		int down = id != MouseEvent.MOUSE_PRESSED ? 0 : right ? InputEvent.BUTTON3_DOWN_MASK : InputEvent.BUTTON1_DOWN_MASK;
		on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(), modifiers | down, at.x, at.y, count, popup,
				right ? MouseEvent.BUTTON3 : MouseEvent.BUTTON1));
	}

	/** Clicks so many times at the same place of the list. @param row 0 for the node's name, from 1 for its states */
	private void clickInList(String node, int row, int times, int modifiers) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			Point at = placeInList(node, row);
			for (int count = 1; count <= times; count++) {
				mouse(nodeList().getList(), MouseEvent.MOUSE_PRESSED, at, count, modifiers, false);
				mouse(nodeList().getList(), MouseEvent.MOUSE_RELEASED, at, count, modifiers, false);
				mouse(nodeList().getList(), MouseEvent.MOUSE_CLICKED, at, count, modifiers, false);
			}
		});
		await(() -> !beliefs().getUpdates().isRunning());
	}

	private Point placeInList(String node, int row) {
		int at = listed().indexOf(node);
		Rectangle cell = nodeList().getList().getCellBounds(at, at);
		return new Point(cell.x + 60, cell.y + 12 + 25 * row);
	}

	@Test
	public void theListShowsWhatIsObserved() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("as on the canvas", "ASTLBEXD", listed());
			assertEquals("[]", evidence().toString());
			assertEquals("0", text("evidenceCount"));
		});
		click("X", 0);
		click("A", 0);
		String notNo = MessageFormat.format(GuiWords.of("evidenceNot"), "no");
		click("S", 1, 2, Shortcuts.menuMask());
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("gone with the first observation", texts(beliefs().getList()).contains(GuiWords.of("evidenceNone")));
			String x = nameOf("X"), a = nameOf("A"), s = nameOf("S");
			assertEquals("in the order of the user", Arrays.asList(x + ", yes", a + ", yes", s + ", " + notNo), evidence());
			assertEquals("3", text("evidenceCount"));
			assertEquals("the others", "TLBED", listed());
			nodeList().getFilterField().setText(nameOf("X").substring(0, 6));
			assertEquals("but the filter finds every node", "X", listed());
			nodeList().getFilterField().setText("");
			all(beliefs().getList().getEvidence(), "nodeValue").get(1).doClick(0);
			assertSame("a click on a row selects the node", node("A"), beliefs().getCanvas().getSelectedNode());
		});
		EdtTestSupport.runOnEdt(() -> all(beliefs().getList().getEvidence(), "takeBack").get(0).doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(new java.util.HashSet<TreeVariable>(Arrays.asList(node("A"), node("S"))), observed().keySet());
	}

	private String nameOf(String node) {
		return nodeList().getNameOf(node(node));
	}

	private String text(String name) {
		return ((javax.swing.JLabel) find(beliefs(), name)).getText();
	}

	/** After the first click the next row's cross is under the pointer. */
	@Test
	public void aDoubleClickOnACrossTakesBackOne() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getList().getEvidence().validate());
		for (int count = 1; count <= 2; count++) {
			int now = count;
			EdtTestSupport.runOnEdt(() -> {
				AbstractButton cross = all(beliefs().getList().getEvidence(), "takeBack").get(0);
				mouse(cross, MouseEvent.MOUSE_PRESSED, new Point(3, 3), now, 0, false);
				mouse(cross, MouseEvent.MOUSE_RELEASED, new Point(3, 3), now, 0, false);
			});
			await(() -> !beliefs().getUpdates().isRunning());
		}
		assertEquals(Collections.singleton(node("A")), observed().keySet());
	}

	@Test
	public void theMenuListOrdersTheNodes() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("D", 0);
		click("T", 0);
		String[][] orders = {{"listOrderCanvas", "ASLBEX", "ASTLBEXD"}, {"listOrderFile", null, null}, {"evidenceTreeOrderAlphabetical", null, null}};
		for (String[] order : orders) {
			EdtTestSupport.runOnEdt(() -> {
				((AbstractButton) find(beliefs().getList().menu(), order[0])).doClick(0);
				String top = listed();
				assertEquals("with every order, what is observed stands only above", 6, top.length());
				assertEquals(-1, top.indexOf('D'));
				assertEquals("the tree goes along", "T".length() + "D".length(), observedOnTopOfTree());
				((AbstractButton) find(beliefs().getList().menu(), "listObservedOnTop")).doClick(0);
				String whole = listed();
				assertEquals(8, whole.length());
				assertEquals("the others keep their order", top, whole.replace("D", "").replace("T", ""));
				if (order[1] != null) {
					assertEquals(order[1], top);
					assertEquals(order[2], whole);
				}
				((AbstractButton) find(beliefs().getList().menu(), "listObservedOnTop")).doClick(0);
				assertEquals(top, listed());
			});
		}
		assertSame(EvidenceTreeOrder.ALPHABETICAL, EvidenceTreeOrder.getPreferred());
	}

	/** @return how many observed nodes the tree has before the first one that isn't */
	private int observedOnTopOfTree() {
		EvidenceTree tree = window.getEvidenceTree();
		int count = 0;
		for (int row = 0; row < tree.getRowCount(); row++) {
			if (tree.getPathForRow(row).getPathCount() == 2) {
				if (!tree.hasEvidence(tree.nodeOfPath(tree.getPathForRow(row)))) {
					break;
				}
				count++;
			}
		}
		return count;
	}

	@Test
	public void anOpenNodeCanBeObservedInTheList() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		clickInList("L", 0, 2, 0);
		assertTrue("a double-click on the name opens it", nodeList().isOpen(node("L")));
		assertSame("and selects it", node("L"), beliefs().getCanvas().getSelectedNode());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("its two states are below its name", 75, nodeList().getList().getCellBounds(3, 3).height);
			assertEquals(25, nodeList().getList().getCellBounds(4, 4).height);
			((AbstractButton) find(beliefs().getList().menu(), "listOpenAll")).doClick(0);
			assertTrue(nodeList().isOpen(node("A")));
		});
		clickInList("A", 1, 2, 0);
		assertEquals("a double-click is one click, also when the list has moved", Collections.singletonMap(node("A"), Observation.is(0)), observed());
		assertSame("and selects nothing", node("L"), beliefs().getCanvas().getSelectedNode());
		clickInList("X", 2, 1, Shortcuts.menuMask());
		assertEquals("one click with the key does nothing", 1, observed().size());
		clickInList("X", 2, 2, Shortcuts.menuMask());
		assertEquals(Observation.isNot(1), observed().get(node("X")));
		EdtTestSupport.runOnEdt(() -> {
			((AbstractButton) find(beliefs().getList().menu(), "listCloseAll")).doClick(0);
			assertEquals(25, nodeList().getList().getCellBounds(0, 0).height);
			key(nodeList().getList(), KeyEvent.VK_RIGHT, 0);
			assertTrue("the arrows do it too", nodeList().isOpen(node("L")));
			key(nodeList().getList(), KeyEvent.VK_LEFT, 0);
			assertFalse(nodeList().isOpen(node("L")));
		});
	}

	private static void key(JComponent on, int key, int modifiers) {
		on.getActionMap().get(on.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(key, modifiers))).actionPerformed(null);
	}

	@Test
	public void whatWaitsHasAnEmptyCircle() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Arrays.asList(nameOf("A") + ", yes", nameOf("X") + ", " + GuiWords.of("evidenceNotCounted") + ", yes"), evidence());
			assertEquals("2", text("evidenceCount"));
			AbstractButton waits = all(beliefs().getList().getEvidence(), "nodeValue").get(1);
			assertTrue(waits.getToolTipText(new MouseEvent(waits, MouseEvent.MOUSE_MOVED, 0, 0, 5, 5, 0, false)).endsWith(GuiWords.of("evidenceWaits")));
			assertEquals("the name has room for the note", GuiWords.of("evidenceWaits"), tip(waits, 1000));
			assertTrue("else the tooltip has it", tip(waits, 120).contains(GuiWords.of("evidenceNotCounted")));
			assertTrue("the panel says it too", details().contains(GuiWords.of("detailsOld")));
		});
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("when all wait, the title says it once", Collections.singletonList(nameOf("X") + ", yes"), evidence());
			assertEquals(MessageFormat.format(GuiWords.of("evidenceNoneCounted"), 1), text("evidenceCount"));
		});
	}

	private static String tip(AbstractButton row, int width) {
		row.setSize(width, 25);
		return row.getToolTipText(new MouseEvent(row, MouseEvent.MOUSE_MOVED, 0, 0, 5, 5, 0, false));
	}

	// ---- the panel

	/** @return the texts that the panel shows, each on a line */
	private String details() {
		return texts(beliefs().getDetails());
	}

	private static String texts(Container in) {
		StringBuilder all = new StringBuilder();
		for (Component each : in.getComponents()) {
			if (each.isVisible()) {
				if (each instanceof JTextPane) {
					all.append(((JTextPane) each).getText()).append('\n');
				} else if (each instanceof javax.swing.JLabel) {
					all.append(((javax.swing.JLabel) each).getText()).append('\n');
				} else if (each instanceof Container) {
					all.append(texts((Container) each));
				}
			}
		}
		return all.toString();
	}

	private String chosen() {
		StringBuilder names = new StringBuilder();
		for (Component each : ((Container) find(beliefs().getDetails(), "beliefChoices")).getComponents()) {
			names.append(((AbstractButton) each).isSelected() ? each.getName() : "");
		}
		return names.toString();
	}

	@Test
	public void thePanelSaysWhatTheEvidenceChanged() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("it is there before anything is selected", beliefs().getPanel().isShowing());
			assertTrue(details().contains(GuiWords.of("detailsNothing")));
			assertTrue(details().contains(MessageFormat.format(GuiWords.of("networkSize"), 8, 8)));
			assertFalse(find(beliefs().getDetails(), "beliefBars").isShowing());
		});
		click("L", -1);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(details().contains(GuiWords.of("detailsProbable")));
			assertFalse("nothing changed yet", details().contains(GuiWords.of("detailsBefore")));
			assertSame("the list goes along", node("L"), nodeList().getSelectedNode());
		});
		click("A", 0);
		click("X", 0);
		click("D", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(details().contains(GuiWords.of("detailsChanged")));
			assertTrue(details().contains(GuiWords.of("detailsBefore")));
			assertTrue(details(), details().contains(MessageFormat.format(GuiWords.of("detailsRaised"), 3, "yes",
					window.getPercentText().format(0.055), window.getPercentText().format(0.4443))));
			assertTrue("a line where it was before", hasLineAt(beliefs().getDetails().getBars(), 0.055));
			all((Container) find(beliefs().getDetails(), "dependsOn"), "nodeValue").get(0).doClick(0);
			assertSame("what it depends on is one click away", node("S"), beliefs().getCanvas().getSelectedNode());
			assertTrue(details().contains(GuiWords.of("dependsNone")));
			Point free = new Point(3, 3);
			mouse(beliefs().getCanvas(), MouseEvent.MOUSE_PRESSED, free, 1, 0, false);
			mouse(beliefs().getCanvas(), MouseEvent.MOUSE_RELEASED, free, 1, 0, false);
			assertNull("a click beside the cards selects none", beliefs().getCanvas().getSelectedNode());
			assertTrue(details().contains(MessageFormat.format(GuiWords.of("detailsCounts"), 3)));
			beliefs().getPanel().getCloseButton().doClick(0);
			assertFalse(beliefs().getPanel().isShowing());
		});
		click("T", -1);
		assertTrue("the next selection opens it", beliefs().getPanel().isShowing());
		EdtTestSupport.runOnEdt(() -> beliefs().clear());
		await(() -> !beliefs().getUpdates().isRunning());
		click("S", 1); // no smoker: cancer gets less likely, and a visit to Asia stays as it was
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(node("L"));
			assertTrue(details(), details().contains(MessageFormat.format(GuiWords.of("detailsLowered"), 1, "yes",
					window.getPercentText().format(0.055), window.getPercentText().format(0.01))));
			beliefs().choose(node("A"));
			assertTrue(details(), details().contains(MessageFormat.format(GuiWords.of("detailsSame"), 1)));
		});
		click("S", 1); // taken back
		click("D", 0); // moves the visit to Asia by less than 0.1 points
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(node("A"));
			assertEquals(0.01, belief("A", 0), 0.001);
			assertNotEquals(0.01, belief("A", 0), 1e-5);
			assertTrue(details(), details().contains(MessageFormat.format(GuiWords.of("detailsLittle"), 1)));
		});
	}

	/** @return whether the first bar has the line at this probability: it stands out above the bar */
	private static boolean hasLineAt(JComponent bars, double probability) {
		BufferedImage image = paint(bars);
		int side = UIScale.scale(5), x = side + (int) Math.round(probability * (bars.getWidth() - 2 * side - UIScale.scale(2)));
		int top = UIScale.scale(35 - 6 - 7);
		return IntStream.rangeClosed(top - UIScale.scale(2), top - 1)
				.allMatch(y -> image.getRGB(x, y) == CanvasPalette.current().text().getRGB());
	}

	@Test
	public void thePanelObserves() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("L", -1);
		EdtTestSupport.runOnEdt(() -> assertEquals("knowNothing", chosen()));
		arrowTo("knowNothing", "knowState0");
		assertTrue("an arrow only moves the focus", observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> key(choice("knowState0"), KeyEvent.VK_ENTER, 0));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Observation.is(0), observed().get(node("L")));
		arrowTo("knowState0", "knowState1");
		assertEquals(Observation.is(0), observed().get(node("L")));
		EdtTestSupport.runOnEdt(() -> { // a button's own keys ask who pressed them
			AbstractButton second = choice("knowState1");
			for (boolean released : new boolean[] {false, true}) {
				Object name = second.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0, released));
				second.getActionMap().get(name).actionPerformed(new java.awt.event.ActionEvent(second, 0, null));
			}
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Observation.is(1), observed().get(node("L")));
		EdtTestSupport.runOnEdt(() -> choice("knowNothing").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> named(beliefs().getDetails(), "knowState1").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Collections.singletonMap(node("L"), Observation.is(1)), observed());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("knowState1", chosen());
			assertNull(find(beliefs().getDetails(), "knowNot"));
			named(beliefs().getDetails(), "knowState1").doClick(0);
			assertEquals("the same answer again changes nothing", "knowState1", chosen());
		});
		click("L", 1, 2, Shortcuts.menuMask());
		EdtTestSupport.runOnEdt(() -> assertEquals("knowNot", chosen()));
		EdtTestSupport.runOnEdt(() -> named(beliefs().getDetails(), "knowNothing").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
		assertTrue(observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("knowNothing", chosen());
			named(beliefs().getDetails(), "editInModel").doClick(0);
		});
		runQueued();
		assertFalse(beliefs().isOpen());
		assertEquals(Collections.singletonList(node("L")), window.getGraphPane().getSelectedGroup());
	}

	private AbstractButton choice(String name) {
		return (AbstractButton) find(beliefs().getDetails(), name);
	}

	/** The down arrow on one choice of the panel. */
	private void arrowTo(String from, String to) throws Throwable {
		EdtTestSupport.runOnEdt(() -> choice(from).requestFocusInWindow());
		await(() -> choice(from).isFocusOwner());
		EdtTestSupport.runOnEdt(() -> key(choice(from), KeyEvent.VK_DOWN, 0));
		await(() -> choice(to).isFocusOwner());
	}

	@Test
	public void uncertainEvidenceFromThePanel() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		boolean[] cancels = {true};
		EdtTestSupport.runOnEdt(() -> window.getEvidenceTree().setLikelihoodEvidenceDialogBuilder((graph, node, owner) -> {
			if (!cancels[0]) { // what the dialog does with OK
				((TreeVariable) node).addLikeliHood(new float[] {0.8f, 0.4f});
			}
			return new JDialog() {
				private static final long serialVersionUID = 1L;

				@Override
				public void setVisible(boolean visible) {
					// the real one waits for the user here
				}
			};
		}));
		click("X", -1);
		EdtTestSupport.runOnEdt(() -> named(beliefs().getDetails(), "knowUncertain").doClick(0));
		runQueued();
		assertTrue(observed().isEmpty());
		assertEquals("knowNothing", chosen());
		cancels[0] = false;
		EdtTestSupport.runOnEdt(() -> named(beliefs().getDetails(), "knowUncertain").doClick(0));
		runQueued();
		await(() -> !beliefs().getUpdates().isRunning());
		assertNotNull(observed().get(node("X")).getLikelihood());
		assertEquals("knowUncertain", chosen());
		assertStatus("Uncertain evidence: " + saidName("X"), "Evid\u00eancia incerta: " + saidName("X"));
		assertEquals("its panel is open, so its row says that it is selected",
				Collections.singletonList(nameOf("X") + ", " + GuiWords.of("beliefCardUncertain") + ", " + GuiWords.of("nodeSelected")), evidence());
		assertEquals(0.198, belief("X", 0), 0.001);
	}

	@Test
	public void aRightClickOffersWhatCanBeSaid() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			JPopupMenu menu = beliefs().menu(node("X"), 0);
			assertEquals(MessageFormat.format(GuiWords.of("stateObserve"), "yes"), named(menu, "stateObserve").getText());
			named(menu, "stateObserve").doClick(0);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Observation.is(0), observed().get(node("X")));
		EdtTestSupport.runOnEdt(() -> {
			assertNotNull(find(beliefs().menu(node("X"), 0), "stateTakeBack"));
			assertNotNull(find(beliefs().menu(node("X"), 1), "stateObserve"));
			assertNull("a name has no state", find(beliefs().menu(node("X"), -1), "stateObserve"));
			assertNotNull(find(beliefs().menu(node("X"), 1), "stateUncertain"));
			named(beliefs().menu(node("X"), 1), "stateNot").doClick(0);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("in the place of the other one", Observation.isNot(1), observed().get(node("X")));
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(named(beliefs().menu(node("X"), 1), "stateNot").isSelected());
			nodeList().setOpen(node("L"), true);
			beliefs().choose(node("L"));
			frame.validate();
			Rectangle box = beliefs().getCanvas().boxOf(node("L"));
			Point2D card = beliefs().getCanvas().toView(new Point2D.Double(box.x + 30, box.y + NodeStyle.HEADER_HEIGHT + 10));
			opensMenu(beliefs().getCanvas(), new Point((int) card.getX(), (int) card.getY()));
			opensMenu(nodeList().getList(), placeInList("L", 1));
			opensMenu(beliefs().getBars(), new Point(20, 20));
			for (JComponent each : new JComponent[] {beliefs().getCanvas(), nodeList().getList(), beliefs().getBars()}) {
				key(each, KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK);
				assertMenuIsOpen();
			}
		});
	}

	/** <i>Not this state</i>, more than once. */
	@Test
	public void severalStatesCanBeRuledOut() throws Throwable {
		open(seasons());
		seeBeliefs();
		click("Season", 0, 2, Shortcuts.menuMask()); // the likeliest state is not on top: the rows have the file's order or the ranking's
		int first = observed().get(node("Season")).getState();
		int second = first == 4 ? 3 : 4, third = first == 5 ? 3 : 5;
		sayNot(second);
		assertEquals(Observation.isNoneOf(Arrays.asList(first, second)), observed().get(node("Season")));
		int low = Math.min(first, second), high = Math.max(first, second);
		assertStatus("Observed: Season is not \u201cs" + low + "\u201d or \u201cs" + high + "\u201d",
				"Observado: Season n\u00e3o \u00e9 \u201cs" + low + "\u201d nem \u201cs" + high + "\u201d");
		List<Integer> two = observed().get(node("Season")).getExcluded();
		String not = GuiWords.of("evidenceNot");
		String names = MessageFormat.format(not, "s" + two.get(0)) + ", " + MessageFormat.format(not, "s" + two.get(1));
		assertEquals(names, beliefs().getObservationText(node("Season"), observed().get(node("Season"))));
		assertEquals(0, belief("Season", first) + belief("Season", second), 1e-6);
		assertFalse("not uncertain", beliefs().getSteps().getUndoTip().contains(GuiWords.of("beliefCardUncertain")));
		sayNot(third);
		assertEquals(3, observed().get(node("Season")).getExcluded().size());
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(node("Season"));
			assertTrue(window.getStatus().getText(), window.getStatus().getText().startsWith(isPortuguese()
					? "Observado: 3 estados de Season exclu\u00eddos" : "Observed: 3 states of Season ruled out"));
			assertEquals("knowNot", chosen());
			AbstractButton choice = (AbstractButton) find(beliefs().getDetails(), "knowNot");
			assertTrue(choice.getText(), choice.getText().contains(MessageFormat.format(GuiWords.of("evidenceRuledOut"), 3)));
			AbstractButton row = all(beliefs().getList().getEvidence(), "nodeValue").get(0);
			assertTrue(tip(row, 230), tip(row, 230).contains(MessageFormat.format(not, "s" + third)));
			assertTrue("a short name leaves its room to the value", Arrays.equals(rightOf(row, 230), rightOf(row, 500)));
			assertTrue(named(beliefs().menu(node("Season"), third), "stateNot").isSelected());
			window.changeToPNEditionPane();
		});
		seeBeliefs();
		assertEquals("after a visit to Model", 3, observed().get(node("Season")).getExcluded().size());
		sayNot(third);
		assertEquals("taken back", two, observed().get(node("Season")).getExcluded());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("undone", 3, observed().get(node("Season")).getExcluded().size());
		click("Season", 0);
		assertFalse("another observation takes their place", observed().get(node("Season")).isNot());
	}

	/** @return the last 130 pixels of a row with that width, where its value stands */
	private static int[] rightOf(JComponent row, int width) {
		row.setSize(width, 24);
		BufferedImage image = new BufferedImage(width, 24, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		row.paint(g);
		g.dispose();
		return image.getRGB(width - 130, 0, 130, 24, null, 0, 130);
	}

	private void sayNot(int state) throws Throwable {
		EdtTestSupport.runOnEdt(() -> named(beliefs().menu(node("Season"), state), "stateNot").doClick(0));
		await(() -> !beliefs().getUpdates().isRunning());
	}

	/** In a node with two states, the second one takes the place of the first. */
	@Test
	public void ofTwoStatesOnlyOneCanBeRuledOut() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("A", 0, 2, Shortcuts.menuMask());
		click("A", 1, 2, Shortcuts.menuMask());
		assertEquals(Observation.isNot(1), observed().get(node("A")));
		String not = "\u201c" + node("A").getStateAt(1) + "\u201d";
		assertStatus("Observed: " + saidName("A") + " is not " + not, "Observado: " + saidName("A") + " n\u00e3o \u00e9 " + not);
	}

	/** A state that the node wasn't in can go, and the others still say the same. */
	@Test
	public void statesThatAreRuledOutFollowAnEdit() throws Throwable {
		ProbabilisticNetwork network = seasons();
		ProbabilisticNode season = (ProbabilisticNode) network.getNode("Season");
		KeptObservation kept = new KeptObservation(season, Observation.isNoneOf(Arrays.asList(1, 4, 5)));
		assertEquals(Observation.isNoneOf(Arrays.asList(1, 4, 5)), kept.on(season));
		season.removeLastState();
		assertEquals(Observation.isNoneOf(Arrays.asList(1, 4)), kept.on(season));
		season.setStateAt("other", 4);
		assertEquals(Observation.isNot(1), kept.on(season));
		assertEquals(Observation.isNoneOf(Arrays.asList(1, 4)), kept.renamed(Collections.singletonMap("s4", "other")).on(season));
		season.setStateAt("s1", 2);
		assertNull("two states have the name", kept.on(season));
	}

	/** The keys on a card: &darr; and Space observe, and the menu key has the entries of the state. */
	@Test
	public void theKeyboardObservesOnACard() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		BeliefCanvas canvas = beliefs().getCanvas();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(node("S"));
			key(canvas, KeyEvent.VK_SPACE, 0, true);
			assertTrue("the card itself has no state", observed().isEmpty());
			key(canvas, KeyEvent.VK_DOWN, 0);
			key(canvas, KeyEvent.VK_DOWN, 0);
			key(canvas, KeyEvent.VK_DOWN, 0); // it ends at the last state
			String heard = canvas.getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.contains(": no "));
			assertSame("the same node", node("S"), canvas.getSelectedNode());
			key(canvas, KeyEvent.VK_SPACE, 0, true);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Observation.is(1), observed().get(node("S")));
		EdtTestSupport.runOnEdt(() -> {
			key(canvas, KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK);
			JPopupMenu open = (JPopupMenu) MenuSelectionManager.defaultManager().getSelectedPath()[0];
			assertNotNull("the state's own entries", find(open, "stateTakeBack"));
			MenuSelectionManager.defaultManager().clearSelectedPath();
			key(canvas, KeyEvent.VK_UP, 0);
			key(canvas, KeyEvent.VK_SPACE, 0, true);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("the focus stayed on the state", Observation.is(0), observed().get(node("S")));
		EdtTestSupport.runOnEdt(() -> {
			key(canvas, KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK);
			assertFalse("another node", node("S") == canvas.getSelectedNode());
			key(canvas, KeyEvent.VK_SPACE, 0, true);
		});
		assertEquals("no state of it has the focus", 1, observed().size());
	}

	/** Space moves the canvas too, so it must not observe a state that nothing shows. */
	@Test
	public void aClickTakesTheFocusOffTheState() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		BeliefCanvas canvas = beliefs().getCanvas();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(node("S"));
			key(canvas, KeyEvent.VK_DOWN, 0);
			assertTrue(canvas.getAccessibleContext().getAccessibleDescription().contains(": "));
		});
		click("S", -1);
		EdtTestSupport.runOnEdt(() -> {
			assertSame(node("S"), canvas.getSelectedNode());
			assertFalse("a screen reader hears the node only", canvas.getAccessibleContext().getAccessibleDescription().contains(": "));
			key(canvas, KeyEvent.VK_SPACE, 0, true);
			assertTrue("nothing showed what Space would observe", observed().isEmpty());
			key(canvas, KeyEvent.VK_DOWN, 0);
			key(canvas, KeyEvent.VK_SPACE, 0, true);
		});
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("the arrows begin at the first state again", Observation.is(0), observed().get(node("S")));
	}

	private static void key(JComponent on, int key, int modifiers, boolean released) {
		Object name = on.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(key, modifiers, released));
		assertNotNull("the key does something", name);
		on.getActionMap().get(name).actionPerformed(null);
	}

	private void opensMenu(JComponent on, Point at) {
		int before = observed().size();
		mouse(on, MouseEvent.MOUSE_PRESSED, at, 1, 0, true);
		mouse(on, MouseEvent.MOUSE_RELEASED, at, 1, 0, false);
		assertMenuIsOpen();
		assertEquals("a right-click observes nothing", before, observed().size());
	}

	private static void assertMenuIsOpen() {
		assertEquals("a menu is open", 1, MenuSelectionManager.defaultManager().getSelectedPath().length);
		MenuSelectionManager.defaultManager().clearSelectedPath();
	}

	/** Below 1000 px the panel, and below 800 px the list, wait behind a button. */
	@Test
	public void inANarrowWindowButtonsOpenTheListAndThePanel() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			AbstractButton list = named(window, "beliefsList"), details = named(window, "beliefsDetails");
			assertFalse(list.isVisible() || details.isVisible());
			EditorColumns columns = beliefs().getColumns();
			columns.setSize(900, 500);
			assertTrue(details.isVisible() && !list.isVisible() && !columns.isPanelOpen());
			columns.setSize(700, 500);
			assertTrue(list.isVisible() && !columns.isListOpen());
			list.doClick(0);
			assertTrue(columns.isListOpen());
			details.doClick(0);
			assertTrue(columns.isPanelOpen() && !columns.isListOpen());
			assertTrue(details.isSelected() && !list.isSelected());
			details.doClick(0);
			columns.setSize(900, 500);
			assertFalse(columns.isPanelOpen());
			clickOnName("T");
			assertSame(node("T"), beliefs().getCanvas().getSelectedNode());
			assertFalse("a click on a card leaves the canvas uncovered", columns.isPanelOpen());
			details.doClick(0);
			assertTrue(columns.isPanelOpen());
			assertTrue(texts(beliefs().getPanel()).contains(node("T").getDescription()));
			clickOnName("S");
			assertTrue("the open panel follows the selection", columns.isPanelOpen() && texts(beliefs().getPanel()).contains(node("S").getDescription()));
		});
	}

	private void clickOnName(String name) {
		BeliefCanvas canvas = beliefs().getCanvas();
		Rectangle box = canvas.boxOf(node(name));
		Point2D place = canvas.toView(new Point2D.Double(box.x + 30, box.y + NodeStyle.HEADER_HEIGHT / 2.0));
		Point at = new Point((int) place.getX(), (int) place.getY());
		mouse(canvas, MouseEvent.MOUSE_PRESSED, at, 1, 0, false);
		mouse(canvas, MouseEvent.MOUSE_RELEASED, at, 1, 0, false);
	}

	/** Several selected nodes are listed, 20 of them until <i>Show all</i>. */
	@Test
	public void manySelectedNodesShowTwentyAndThenAll() throws Throwable {
		open(star(22, i -> new float[] {.9f, .1f, .2f, .8f}));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().getCanvas().selectAll();
			assertEquals(20, all(beliefs().getDetails(), "nodeValue").size());
			AbstractButton more = all(beliefs().getDetails(), "nodeValuesAll").get(0);
			assertEquals(MessageFormat.format(GuiWords.of("nodeValuesAll"), 23), more.getText());
			more.doClick(0);
			assertEquals(23, all(beliefs().getDetails(), "nodeValue").size());
		});
	}

	/** What a plug-in or a test asks today's view for stays there. */
	@Test
	public void theBoundsGoToWhereTheirViewIs() throws Throwable {
		open(load(ASIA));
		Component bounds = window.getNetWindowCompilation().getBoundsPanel();
		assertFalse(javax.swing.SwingUtilities.isDescendingFrom(bounds, beliefs()));
		seeBeliefs();
		assertTrue(javax.swing.SwingUtilities.isDescendingFrom(bounds, beliefs().getPanel()));
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(withoutCards()));
		runQueued();
		assertTrue(javax.swing.SwingUtilities.isDescendingFrom(bounds, window.getNetWindowCompilation().getCenterPanel()));
	}

	/** A network with ranges shows its bounds in the panel of <i>Beliefs</i>, and they follow what is observed. */
	@Test
	public void aNetworkWithRangesShowsItsBounds() throws Throwable {
		File file = BoundsPanelTest.saveNetwork(folder.getRoot(), true);
		open((ProbabilisticNetwork) new NetIO().load(file));
		EdtTestSupport.runOnEdt(() -> window.setFile(file));
		seeBeliefs();
		BoundsPanel bounds = window.getNetWindowCompilation().getBoundsPanel();
		await(() -> bounds.getShown() != null && bounds.getShown().getData().getJSONObject("evidence").isEmpty());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(bounds.isShowing() && SwingUtilities.isDescendingFrom(bounds, beliefs().getPanel()));
			assertEquals(0.005, bounds.getShown().getData().getJSONArray("lower").getDouble(0), 1e-4);
			assertEquals(0.02, bounds.getShown().getData().getJSONArray("upper").getDouble(0), 1e-4);
		});
		click("Test", 0);
		await(() -> bounds.getShown().isOk() && bounds.getShown().getData().getJSONObject("evidence").has("Test"));
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(0.0506857483602, bounds.getShown().getData().getJSONArray("lower").getDouble(0), 1e-6);
			assertEquals(0.3925619834711, bounds.getShown().getData().getJSONArray("upper").getDouble(0), 1e-6);
		});
	}

	// ---- moving a card

	/** Presses on a card, 5 px from its top or in a row, drags it so far on the screen, and lets go. @param row -1 for its name */
	private void drag(String node, int row, int right, int down) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			Rectangle box = canvas.boxOf(window.getSingleEntityNetwork().getNode(node));
			Point2D place = canvas.toView(new Point2D.Double(box.x + 30, box.y + NodeStyle.HEADER_HEIGHT + (row + 0.5) * NodeStyle.STATE_ROW_HEIGHT));
			drag(new Point((int) place.getX(), (int) place.getY()), right, down);
		});
		runQueued();
	}

	/** Drags from a place on the screen, on the interface thread. */
	private void drag(Point from, int right, int down) {
		BeliefCanvas canvas = beliefs().getCanvas();
		mouse(canvas, MouseEvent.MOUSE_PRESSED, from, 1, InputEvent.BUTTON1_DOWN_MASK, false);
		for (int step = 1; step <= 4; step++) {
			Point at = new Point(from.x + right * step / 4, from.y + down * step / 4);
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK,
					at.x, at.y, 0, false, MouseEvent.NOBUTTON));
		}
		mouse(canvas, MouseEvent.MOUSE_RELEASED, new Point(from.x + right, from.y + down), 1, 0, false);
		frame.validate();
	}

	private List<String> selected() {
		List<String> names = new ArrayList<String>();
		beliefs().getCanvas().getSelectedNodes().forEach(node -> names.add(node.getName()));
		return names;
	}

	/** &#8679; and a click adds a card or takes it out, also on a state, which isn't observed then. */
	@Test
	public void severalCardsCanBeSelected() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		click("X", -1);
		click("S", 0, 1, InputEvent.SHIFT_DOWN_MASK);
		click("D", -1, 1, InputEvent.SHIFT_DOWN_MASK);
		assertEquals(Arrays.asList("X", "S", "D"), selected());
		assertTrue("nothing is observed", observed().isEmpty());
		assertNull("no single node", beliefs().getCanvas().getSelectedNode());
		String title = MessageFormat.format(GuiWords.of("nodesSelected"), 3);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(title, beliefs().getCanvas().getAccessibleContext().getAccessibleDescription());
			assertEquals(3, rowsOfPanel().size());
			assertFalse("no question about several", find(beliefs().getDetails(), "beliefChoices").isShowing());
			assertFalse(beliefs().getBars().isShowing());
		});
		click("S", -1, 1, InputEvent.SHIFT_DOWN_MASK);
		assertEquals("taken out", Arrays.asList("X", "D"), selected());
		EdtTestSupport.runOnEdt(() -> beliefs().observe(node("S"), Observation.is(0)));
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Arrays.asList("X", "D"), selected());
			AbstractButton second = rowsOfPanel().get(1);
			assertTrue(second.getAccessibleContext().getAccessibleName().contains(beliefs().getMostLikelyText(node("D"))));
			second.doClick(0);
			assertEquals("only that one", Arrays.asList("D"), selected());
			assertTrue(beliefs().getBars().isShowing());
			key(beliefs().getCanvas(), Shortcuts.menuKey(KeyEvent.VK_A).getKeyCode(), Shortcuts.menuKey(KeyEvent.VK_A).getModifiers());
			assertEquals(8, selected().size());
			window.changeToPNEditionPane();
		});
		seeBeliefs();
		assertEquals("after a visit to Model", 8, selected().size());
		click("D", -1);
		assertEquals("a click without a drag", Arrays.asList("D"), selected());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectAllNodes()); // Edit > Select All, with the focus elsewhere
		assertEquals(8, selected().size());
		EdtTestSupport.runOnEdt(() -> key(beliefs().getCanvas(), KeyEvent.VK_DOWN, 0));
		assertEquals("the keyboard goes to the states of one node", 1, selected().size());
	}

	private List<AbstractButton> rowsOfPanel() {
		return all((Container) find(beliefs().getDetails(), "dependsOn"), "nodeValue");
	}

	/** A frame selects the cards that are inside it, and they move together. */
	@Test
	public void cardsInAFrameMoveTogether() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		BeliefCanvas canvas = beliefs().getCanvas();
		EdtTestSupport.runOnEdt(() -> {
			Rectangle top = canvas.boxOf(node("A")).union(canvas.boxOf(node("S")));
			Point2D from = canvas.toView(new Point2D.Double(top.x - 4, top.y - 4)), to = canvas.toView(new Point2D.Double(top.getMaxX() + 4, top.getMaxY() + 4));
			drag(new Point((int) from.getX(), (int) from.getY()), (int) (to.getX() - from.getX()) + 1, (int) (to.getY() - from.getY()) + 1);
			assertTrue("beside the cards", canvas.getSelectedNodes().size() > 1);
		});
		List<String> inside = selected();
		assertTrue(inside.toString(), inside.contains("A") && inside.contains("S") && inside.size() < 8);
		assertFalse("only selected", canvas.hasMovedCards());
		Map<String, Rectangle> before = cards();
		drag("A", 0, 24, 16);
		Map<String, Rectangle> after = cards();
		Set<Point> ways = new HashSet<Point>();
		for (String name : before.keySet()) {
			Point way = new Point(after.get(name).x - before.get(name).x, after.get(name).y - before.get(name).y);
			if (inside.contains(name)) {
				ways.add(way);
			} else {
				assertEquals(name, new Point(), way);
			}
		}
		assertEquals("all go the same way", 1, ways.size());
		assertFalse(ways.contains(new Point()));
		assertTrue("the state under the pointer isn't observed", observed().isEmpty());
		assertEquals("still selected", inside, selected());
		assertEquals(GuiWords.of("cardsMoved"), window.getStatus().getText());
		drag("A", -1, -5000, -5000);
		for (String name : inside) {
			assertTrue("the first one at the edge stops all", cards().get(name).x >= 8 && cards().get(name).y >= 8);
			assertEquals(cards().get("A").x - before.get("A").x, cards().get(name).x - before.get(name).x);
		}
	}

	@Test
	public void cardsCanBeAlignedAndDistributed() throws Throwable {
		ProbabilisticNetwork network = load(ASIA);
		open(network);
		Map<String, String> places = places(network);
		seeBeliefsInALargeWindow();
		click("X", -1);
		EdtTestSupport.runOnEdt(() -> assertNull("one card", named(beliefs().menu(node("X"), -1), "cardsAlign")));
		click("S", -1, 1, InputEvent.SHIFT_DOWN_MASK);
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("two have one gap", named(beliefs().menu(node("X"), -1), "cardsDistribute").isEnabled());
			assertNull("not one of them", named(beliefs().menu(node("D"), -1), "cardsAlign"));
		});
		click("D", -1, 1, InputEvent.SHIFT_DOWN_MASK);
		String[] names = {"X", "S", "D"};
		Map<String, Rectangle> before = cards();
		arrange("cardsAlign", "cardsLeft");
		int left = Math.min(before.get("X").x, Math.min(before.get("S").x, before.get("D").x));
		for (String name : names) {
			assertEquals(left, cards().get(name).x);
			assertEquals(before.get(name).y, cards().get(name).y);
		}
		assertEquals(GuiWords.of("cardsMoved"), window.getStatus().getText());
		arrange("cardsAlign", "cardsBottom");
		assertEquals(cards().get("X").getMaxY(), cards().get("S").getMaxY(), 0);
		assertEquals(cards().get("X").getMaxY(), cards().get("D").getMaxY(), 0);
		EdtTestSupport.runOnEdt(beliefs()::putCardsBack);
		assertEquals(before, cards());
		arrange("cardsAlign", "cardsRight");
		assertEquals(cards().get("X").getMaxX(), cards().get("D").getMaxX(), 0);
		arrange("cardsAlign", "cardsTop");
		assertEquals(cards().get("X").y, cards().get("D").y);
		EdtTestSupport.runOnEdt(beliefs()::putCardsBack);
		for (boolean across : new boolean[] {true, false}) {
			arrange("cardsDistribute", across ? "cardsAcross" : "cardsDown");
			List<Rectangle> boxes = new ArrayList<Rectangle>();
			for (String name : names) {
				boxes.add(cards().get(name));
			}
			boxes.sort(Comparator.comparingDouble(box -> across ? box.getCenterX() : box.getCenterY()));
			Rectangle one = boxes.get(0), two = boxes.get(1), three = boxes.get(2);
			assertEquals(across ? two.x - one.getMaxX() : two.y - one.getMaxY(), across ? three.x - two.getMaxX() : three.y - two.getMaxY(), 1);
		}
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNEditionPane();
			assertEquals("Model isn't touched", places, places(network));
			File saved = File.createTempFile("arranged", ".net");
			new NetIO().save(saved, network);
			assertEquals("nor is the file", places, places(load(saved.getPath())));
			assertTrue(saved.delete());
		});
	}

	private void arrange(String menu, String how) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JMenu open = (JMenu) named(beliefs().menu(node("X"), -1), menu);
			((AbstractButton) find(open.getPopupMenu(), how)).doClick(0);
			frame.validate();
		});
		runQueued();
	}

	/** A node can be shown as a shape: it keeps its place, shows no state, and stays so after an update (#2989, part 6). */
	@Test
	public void aNodeShowsAsAShapeAndWithBarsAgain() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Map<String, Rectangle> before = cards();
		assertNull("not for one that is one already", shapeEntry("X", "cardBars"));
		byte[] savedWithBars = saved(window.getSingleEntityNetwork());
		choose("X", "cardShape");
		Rectangle card = before.get("X"), shape = cards().get("X");
		assertTrue(shape.toString(), card.contains(shape) && shape.height < card.height);
		assertEquals("in its middle", card.getCenterX(), shape.getCenterX(), 1);
		assertEquals("the others keep their places", before.get("S"), cards().get("S"));
		EdtTestSupport.runOnEdt(() -> {
			assertFalse("it doesn't count as a change", window.hasUnsavedChanges());
			assertFalse("Undo doesn't list it", window.getGraphPane().getUndoManager().canUndo() || steps().canUndo());
		});
		assertArrayEquals("nor is it saved", savedWithBars, saved(window.getSingleEntityNetwork()));
		click("X", -1); // a click on a shape selects it, and observes nothing
		assertTrue(observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			assertEquals(node("X"), canvas.getSelectedNode());
			String heard = canvas.getAccessibleContext().getAccessibleDescription();
			assertTrue(heard, heard.startsWith(node("X").getDescription() + ": ") && heard.contains(node("X").getStateAt(1) + " "));
			assertTrue("all its numbers: " + heard, heard.endsWith(": " + node("X").getStateAt(0) + " " + window.getPercentText().format(belief("X", 0))
					+ ", " + node("X").getStateAt(1) + " " + window.getPercentText().format(belief("X", 1))));
			assertTrue(press(canvas, KeyEvent.VK_DOWN, 0));
			canvas.spaceTapped();
			assertEquals("no state has the focus", heard, canvas.getAccessibleContext().getAccessibleDescription());
		});
		assertTrue(observed().isEmpty());
		EdtTestSupport.runOnEdt(() -> assertFalse("no states to click", find(beliefs().getDetails(), "knowHint").isVisible()));
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			for (int key : new int[] {KeyEvent.VK_F10, KeyEvent.VK_CONTEXT_MENU}) {
				key(canvas, key, key == KeyEvent.VK_F10 ? InputEvent.SHIFT_DOWN_MASK : 0);
				JPopupMenu menu = (JPopupMenu) MenuSelectionManager.defaultManager().getSelectedPath()[0];
				assertNotNull("the menu of the right button", find(menu, "cardBars"));
				MenuSelectionManager.defaultManager().clearSelectedPath();
			}
			boolean reached = false;
			for (Node from : window.getSingleEntityNetwork().getNodes()) {
				for (int way : new int[] {KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN}) {
					if (!reached && from != node("X")) {
						beliefs().choose(from);
						key(canvas, way, InputEvent.ALT_DOWN_MASK);
						reached = canvas.getSelectedNode() == node("X");
					}
				}
			}
			assertTrue("an arrow with Option reaches it", reached);
			canvas.requestFocusInWindow();
		});
		await(() -> beliefs().getCanvas().isFocusOwner());
		EdtTestSupport.runOnEdt(() -> beliefs().getCanvas().dispatchEvent(new KeyEvent(beliefs().getCanvas(), KeyEvent.KEY_PRESSED,
				System.currentTimeMillis(), 0, KeyEvent.VK_F6, KeyEvent.CHAR_UNDEFINED)));
		await(() -> {
			Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			return owner != null && SwingUtilities.isDescendingFrom(owner, beliefs().getPanel());
		});
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("where it can be observed", find(beliefs().getDetails(), "knowState0").isShowing());
			node("X").addLikeliHood(new float[] {0.8f, 0.4f});
			window.evidenceEntered();
		});
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(GuiWords.of("beliefCardUncertain"), beliefs().getShapeText(node("X")));
			window.getGraphPane().undo();
		});
		await(() -> !beliefs().getUpdates().isRunning());
		choose("X", "cardBars");
		EdtTestSupport.runOnEdt(() -> assertTrue(find(beliefs().getDetails(), "knowHint").isVisible()));
		choose("X", "cardShape");
		click("S", 0); // an update keeps the choice
		assertEquals(shape.height, cards().get("X").height);
		choose("S", "cardShape"); // an observed node says what it was observed as
		EdtTestSupport.runOnEdt(() -> assertEquals(node("S").getStateAt(0), beliefs().getShapeText(node("S"))));
		EdtTestSupport.runOnEdt(window::changeToPNEditionPane); // so does a visit to Model
		seeBeliefs();
		assertEquals(shape.height, cards().get("X").height);
		choose("X", "cardBars");
		assertEquals(before.get("X"), cards().get("X"));
	}

	/** A drag of a shape stops at the edges as a card does: it never jumps back, and no other node moves. */
	@Test
	public void aDraggedShapeStopsAtTheEdgesAndMovesNothingElse() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		choose("X", "cardShape");
		for (int way : new int[] {1, -1}) {
			Map<String, Rectangle> before = cards();
			dragShape("X", way * 6, way * 6);
			assertFalse("it follows the drag", way * (cards().get("X").x - before.get("X").x) < 0);
			dragShape("X", way * 3000, way * 3000);
			Map<String, Rectangle> after = cards();
			assertTrue("in the drag's direction", way * (after.get("X").x - before.get("X").x) > 0);
			assertEquals("a node that wasn't dragged", before.get("S"), after.get("S"));
			assertEquals(before.get("A"), after.get("A"));
		}
	}

	/** Names that don't fit under a shape's name are counted, as in Model. */
	@Test
	public void aShapeCountsStateNamesThatDoNotFit() throws Throwable {
		ProbabilisticNetwork network = load(ASIA);
		Node x = network.getNode("X"); // two states, so it is the width that decides
		x.setStateAt("a very long name of the first state", 0);
		x.setStateAt("a very long name of the second state", 1);
		open(network);
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(ModelNodeLines.of(node("X")).get(1), beliefs().getShapeText(node("X")));
			assertEquals(ModelNodeLines.of(node("S")).get(0), beliefs().getShapeText(node("S")));
		});
	}

	private void dragShape(String node, int right, int down) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			BeliefCanvas canvas = beliefs().getCanvas();
			Rectangle box = canvas.boxOf(node(node));
			Point2D place = canvas.toView(new Point2D.Double(box.getCenterX(), box.getCenterY()));
			drag(new Point((int) place.getX(), (int) place.getY()), right, down);
		});
		runQueued();
	}

	/** The entry is for every selected chance node, and shapes can be aligned. */
	@Test
	public void severalSelectedNodesBecomeShapes() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Map<String, Rectangle> before = cards();
		int[] bars = new int[1];
		EdtTestSupport.runOnEdt(() -> bars[0] = count(paint(beliefs().getCanvas().getPicture()), CanvasPalette.current().mostLikely()));
		assertTrue("the picture has the bars", bars[0] > 100);
		EdtTestSupport.runOnEdt(beliefs().getCanvas()::selectAll);
		choose("X", "cardShape");
		EdtTestSupport.runOnEdt(() -> assertEquals("a picture, and so paper, shows shapes too", 0,
				count(paint(beliefs().getCanvas().getPicture()), CanvasPalette.current().mostLikely())));
		for (String name : before.keySet()) {
			assertTrue(name, cards().get(name).height < before.get(name).height);
		}
		Map<String, Rectangle> shapes = cards();
		EdtTestSupport.runOnEdt(() -> {
			JPopupMenu menu = beliefs().menu(node("X"), -1);
			Component before2 = menu.getComponent(menu.getComponentZOrder(named(menu, "cardsAlign")) - 1);
			assertEquals("one group", "cardBars", before2.getName());
		});
		arrange("cardsAlign", "cardsLeft");
		int left = shapes.values().stream().mapToInt(box -> box.x).min().getAsInt();
		for (String name : shapes.keySet()) {
			assertEquals(name, left, cards().get(name).x);
			assertEquals(name, shapes.get(name).y, cards().get(name).y);
		}
		EdtTestSupport.runOnEdt(beliefs()::putCardsBack);
		assertEquals(shapes, cards());
		choose("X", "cardBars");
		assertEquals(before, cards());
	}

	/** Shapes beside cards, one of them observed and one with uncertain evidence, for the pull request. */
	@Test
	public void picturesOfOldBeliefs() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("A", 0);
			EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
			click("X", 0);
			click("L", -1);
			picture(look, "old-");
			EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(true));
			await(() -> !beliefs().getUpdates().isOutOfDate());
			switchToChanging(new Changing());
			click("B", 0);
			picture(look, "copy-");
		}
	}

	@Test
	public void picturesOfShapes() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("A", 0);
			click("X", 0);
			for (String name : new String[] {"A", "S", "T"}) {
				choose(name, "cardShape");
			}
			click("L", -1);
			picture(look, "shapes-");
		}
	}

	private AbstractButton shapeEntry(String node, String entry) throws Throwable {
		AbstractButton[] found = new AbstractButton[1];
		EdtTestSupport.runOnEdt(() -> found[0] = named(beliefs().menu(node(node), -1), entry));
		return found[0];
	}

	private void choose(String node, String entry) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			named(beliefs().menu(node(node), -1), entry).doClick(0);
			frame.validate();
		});
		runQueued();
	}

	/** Three cards selected, and the menu of one of them, for the pull request. */
	@Test
	public void picturesOfSeveralCards() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("X", 0);
			click("S", -1);
			click("X", -1, 1, InputEvent.SHIFT_DOWN_MASK);
			click("D", -1, 1, InputEvent.SHIFT_DOWN_MASK);
			picture(look, "several-");
		}
	}

	/** The menu <i>More</i>, for the pull request. */
	@Test
	public void picturesOfMore() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("X", 0);
			EdtTestSupport.runOnEdt(() -> named(window.getNetWindowCompilation(), "beliefsMore").doClick(0));
			runQueued();
			picture(look, "more-");
			EdtTestSupport.runOnEdt(() -> MenuSelectionManager.defaultManager().clearSelectedPath());
		}
	}

	/** For the eye: the filter in <i>Beliefs</i>, and what is saved as a picture. */
	@Test
	public void picturesOfTheFilterAndOnPaper() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("X", 0);
			String end = (look.isDark() ? "dark-" : "light-") + Locale.getDefault().getLanguage() + ".png";
			EdtTestSupport.runOnEdt(() -> {
				new File("target/screenshots").mkdirs();
				ImageIO.write(paint(beliefs().getCanvas().getPicture()), "png", new File("target/screenshots/beliefs-paper-" + end));
				JTable table = window.getController().makeTable(window.getSingleEntityNetwork().getNode("D")).getTable();
				table.setSize(table.getPreferredSize());
				table.doLayout();
				ImageIO.write(paint(table), "png", new File("target/screenshots/beliefs-table-" + end));
				beliefs().getCanvas().setSelectedNode(null);
				beliefs().showFilter();
			});
			filter("A", "S", "D", "X");
			picture(look, "filter-");
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().getSearchPopup().dispose());
			EdtTestSupport.settle();
		}
	}

	private Map<String, Rectangle> cards() {
		Map<String, Rectangle> cards = new TreeMap<String, Rectangle>();
		for (Node node : window.getSingleEntityNetwork().getNodes()) {
			cards.put(node.getName(), beliefs().getCanvas().boxOf(node));
		}
		return cards;
	}

	/** @return the entry <i>Put the cards back</i> of a new menu */
	private AbstractButton putBack() {
		return named(((BeliefsHeader) find(window.getNetWindowCompilation(), "beliefsHeader")).menu(window.getNetWindowCompilation(), beliefs(),
				unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName())), "morePutCardsBack");
	}

	/** The canvas is as large as the window lets it be, at 100%. */
	private void seeBeliefsInALargeWindow() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1600, 1000);
			window.setBounds(0, 0, 1500, 900);
			frame.validate();
		});
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> beliefs().getCanvas().setZoom(1));
		EdtTestSupport.settle();
	}

	/** D14: a move changes neither the network nor its file, and no other card. */
	@Test
	public void aMoveChangesOnlyTheView() throws Throwable {
		ProbabilisticNetwork network = load(ASIA);
		open(network);
		Map<String, String> before = places(network);
		seeBeliefsInALargeWindow();
		Map<String, Rectangle> cards = cards();
		assertFalse(putBack().isEnabled());
		drag("X", -1, 40, 30);
		Map<String, Rectangle> expected = new TreeMap<String, Rectangle>(cards);
		expected.get("X").translate(40, 30);
		assertEquals(expected, cards());
		assertSame(node("X"), beliefs().getCanvas().getSelectedNode());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(before, places(network));
			assertFalse("it doesn't count as a change", window.hasUnsavedChanges());
			assertFalse("Undo doesn't list it", window.getGraphPane().getUndoManager().canUndo());
			window.changeToPNEditionPane();
			assertEquals(before, places(network));
			File saved = File.createTempFile("moved", ".net");
			new NetIO().save(saved, network);
			assertEquals(before, places(load(saved.getPath())));
			assertTrue(saved.delete());
		});
		SwingUtilities.invokeLater(window::doDefaultCloseAction); // as its close button
		await(() -> window.isClosed() || question(JOptionPane.class) != null);
		assertTrue("closing it asks nothing", window.isClosed());
	}

	/** The canvas would lose the panel's width, and the cards would slide under the pointer. */
	@Test
	public void aDragLeavesThePanelAsItIs() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		for (int row : new int[] {-1, 0}) {
			EdtTestSupport.runOnEdt(() -> {
				beliefs().getColumns().setPanelOpen(false);
				frame.validate();
			});
			Map<String, Rectangle> before = cards();
			drag("X", row, 40, 30);
			drag("D", row, 10, 10);
			assertFalse(beliefs().getColumns().isPanelOpen());
			assertEquals("nothing slides", before.get("S"), cards().get("S"));
			assertSame(node("D"), beliefs().getCanvas().getSelectedNode());
			click("D", -1);
			assertTrue("a click opens it", beliefs().getColumns().isPanelOpen());
			drag("X", row, 10, 10);
			assertTrue("an open one stays", beliefs().getColumns().isPanelOpen());
			assertEquals("and shows the node", nameOf("X"), beliefs().getBars().getAccessibleContext().getAccessibleName());
		}
	}

	/** A card is mostly states, so it can be dragged by them. A hand that isn't quite still observes. */
	@Test
	public void draggingAStateObservesNothing() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Rectangle before = cards().get("A");
		drag("A", 0, 3, 2);
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("still a click", Collections.singleton(node("A")), observed().keySet());
		assertEquals(before, cards().get("A"));
		drag("A", 1, 30, 20);
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals(Collections.singletonMap(node("A"), Observation.is(0)), observed());
		before.translate(30, 20);
		assertEquals(before, cards().get("A"));
		click("A", 0);
		assertTrue("a click goes to where the card is now", observed().isEmpty());
	}

	@Test
	public void theStatusLineExplainsTheFirstMove() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		EdtTestSupport.runOnEdt(() -> window.setStatus("before"));
		drag("X", -1, 10, 10);
		assertEquals(GuiWords.of("cardsMoved"), window.getStatus().getText());
		assertEquals("a screen reader reads it", GuiWords.of("cardsMoved"), statusLine(window.getNetWindowCompilation()).getText());
		drag("X", -1, 10, 10);
		assertEquals("the same node", GuiWords.of("cardsMoved"), window.getStatus().getText());
		click("D", -1);
		assertEquals("another node", "before", window.getStatus().getText());
		drag("D", -1, 10, 10);
		assertEquals("once for each network", "before", window.getStatus().getText());
	}

	/** Another button ends the drag. The card stays where it is, so this was a move too. */
	@Test
	public void theRightButtonDuringTheFirstDragLeavesTheExplanation() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Rectangle expected = new Rectangle(cards().get("X"));
		EdtTestSupport.runOnEdt(() -> {
			window.setStatus("before");
			BeliefCanvas canvas = beliefs().getCanvas();
			Rectangle box = canvas.boxOf(node("X"));
			Point2D place = canvas.toView(new Point2D.Double(box.x + 30, box.y + 5));
			Point from = new Point((int) place.getX(), (int) place.getY());
			Point to = new Point(from.x + 40, from.y + 30);
			mouse(canvas, MouseEvent.MOUSE_PRESSED, from, 1, InputEvent.BUTTON1_DOWN_MASK, false);
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK,
					to.x, to.y, 0, false, MouseEvent.NOBUTTON));
			assertEquals("not while the card is dragged", "before", window.getStatus().getText());
			canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
					InputEvent.BUTTON1_DOWN_MASK | InputEvent.BUTTON3_DOWN_MASK, to.x, to.y, 1, false, MouseEvent.BUTTON3));
		});
		runQueued();
		expected.translate(40, 30);
		assertEquals(expected, cards().get("X"));
		assertEquals(GuiWords.of("cardsMoved"), window.getStatus().getText());
	}

	@Test
	public void escAndAnObservationTakeTheExplanationAway() throws Throwable {
		for (boolean esc : new boolean[] {true, false}) {
			closeProgram();
			open(load(ASIA));
			seeBeliefsInALargeWindow();
			drag("X", -1, 10, 10);
			assertEquals(GuiWords.of("cardsMoved"), window.getStatus().getText());
			javax.swing.Action hide = beliefs().getActionMap().get("hideNotice");
			assertTrue(hide.isEnabled());
			if (esc) {
				EdtTestSupport.runOnEdt(() -> {
					Object bound = beliefs().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
							.get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
					beliefs().getActionMap().get(bound).actionPerformed(null);
				});
			} else {
				click("A", 0);
			}
			assertFalse(window.getStatus().getText(), GuiWords.of("cardsMoved").equals(window.getStatus().getText()));
			assertFalse("Esc is free for something else", hide.isEnabled());
		}
	}

	@Test
	public void theCardsGoBack() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Map<String, Rectangle> cards = cards();
		drag("X", -1, 40, 30);
		drag("A", -1, 5000, 5000); // no further than the edge
		drag("D", -1, -5000, -5000);
		EdtTestSupport.runOnEdt(() -> {
			Rectangle canvas = new Rectangle(beliefs().getCanvas().getModelSize());
			assertTrue(canvas.contains(cards().get("A")));
			assertTrue(canvas.contains(cards().get("D")));
			assertEquals("the others stay", cards.get("S"), cards().get("S"));
			assertTrue(putBack().isEnabled());
			putBack().doClick(0);
			assertFalse(putBack().isEnabled());
			frame.validate();
		});
		assertEquals(cards, cards());
	}

	/** Until the places are worked out again. */
	@Test
	public void aMoveLastsUntilAnEditInModel() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		Map<String, Rectangle> cards = cards();
		drag("X", -1, 40, 30);
		Map<String, Rectangle> moved = cards();
		click("A", 0);
		assertEquals("evidence", moved, cards());
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		seeBeliefs();
		assertEquals("nothing was edited", moved, cards());
		EdtTestSupport.runOnEdt(() -> {
			window.changeToPNEditionPane();
			window.getSingleEntityNetwork().removeEdge(window.getSingleEntityNetwork().getEdge(node("A"), node("T")));
		});
		seeBeliefs();
		assertEquals("an arc less", cards, cards());
		assertFalse(putBack().isEnabled());
	}

	/** Where the canvas scrolls, it gets larger for a card that leaves it, and the other cards stay where they are. */
	@Test
	public void aCanvasThatScrollsGetsLarger() throws Throwable {
		open(load("examples/bn/net/alarm.net"));
		seeBeliefsInALargeWindow();
		BeliefCanvas canvas = beliefs().getCanvas();
		Map<String, Rectangle> before = cards();
		String[] last = new String[1];
		before.forEach((name, box) -> last[0] = last[0] == null || box.getMaxX() > before.get(last[0]).getMaxX() ? name : last[0]);
		int width = canvas.getModelPreferredSize().width;
		drag(last[0], -1, 200, 0);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(canvas.getModelPreferredSize().width > width);
			Map<String, Rectangle> expected = new TreeMap<String, Rectangle>(before);
			Rectangle right = new Rectangle(before.get(last[0]));
			right.translate(200, 0);
			expected.put(last[0], right);
			assertEquals(expected, cards());
		});
		drag(last[0], -1, -200, 0);
		assertEquals("the room stays, so that nothing slides", before, cards());
		EdtTestSupport.runOnEdt(() -> {
			canvas.zoomToFit(1);
			canvas.setZoom(1);
			assertEquals(width, canvas.getModelPreferredSize().width);
		});
	}

	/** One card can cover another one now: the one on top gets the click. */
	@Test
	public void theCardOnTopGetsTheClick() throws Throwable {
		open(load(ASIA));
		seeBeliefsInALargeWindow();
		for (String[] pair : new String[][] {{"A", "S"}, {"S", "A"}}) {
			Rectangle from = cards().get(pair[0]), to = cards().get(pair[1]);
			drag(pair[0], -1, to.x - from.x, to.y - from.y);
			click(pair[1], 0);
			assertEquals(Collections.singleton(node(pair[0])), observed().keySet());
			EdtTestSupport.runOnEdt(() -> {
				named(window, "clearEvidence").doClick(0);
				beliefs().putCardsBack();
			});
			await(() -> !beliefs().getUpdates().isRunning());
		}
	}

	// ---- while the updates wait

	/** The node held the old state, so the new one looked like nothing new. */
	@Test
	public void whatWasTakenBackCanBeEnteredAgainInTheTree() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		click("X", 0);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		click("X", 0);
		assertTrue(observed().isEmpty());
		runQueued();
		assertFalse("its node doesn't hold it any more", node("X").hasEvidence());
		EdtTestSupport.runOnEdt(() -> {
			node("X").addFinding(0);
			window.evidenceEntered();
		});
		runQueued();
		assertEquals(Collections.singletonMap(node("X"), Observation.is(0)), observed());
	}

	/** The same for uncertain evidence with the same numbers: the algorithm makes another node for it. */
	@Test
	public void uncertainEvidenceThatWasTakenBackCanComeAgain() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		somebodyElsePropagates("X", 0.8f, 0.2f);
		EdtTestSupport.runOnEdt(() -> {
			beliefs().getUpdates().setAtOnce(false);
			beliefs().observe(node("X"), null);
		});
		runQueued();
		somebodyElsePropagates("S", 0.6f, 0.4f);
		assertEquals("what was taken back stays away", Collections.singleton(node("S")), observed().keySet());
		somebodyElsePropagates("X", 0.8f, 0.2f);
		assertEquals(Observation.uncertain(0.8f, 0.2f), observed().get(node("X")));
	}

	/** The algorithm had made a node for it, which stayed. */
	@Test
	public void clearEvidenceAlsoClearsUncertainEvidenceThatAnotherPropagated() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		int nodes = window.getSingleEntityNetwork().getNodeCount();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().getUpdates().setAtOnce(false);
			node("X").addLikeliHood(new float[] {0.8f, 0.4f});
			window.getController().getSENController().propagate();
		});
		runQueued();
		assertEquals("it waits, like the others", Collections.singleton(node("X")), observed().keySet());
		assertEquals(0.11, belief("X", 0), 0.001);
		EdtTestSupport.runOnEdt(() -> named(window, "clearEvidence").doClick(0));
		runQueued();
		EdtTestSupport.runOnEdt(() -> window.getEvidenceTree().updateTree(false)); // looks again
		runQueued();
		assertTrue(observed().isEmpty());
		assertEquals(nodes, window.getSingleEntityNetwork().getNodeCount());
		click("A", 0);
		press(KeyEvent.VK_ENTER, 0);
		assertEquals(Collections.singleton(node("A")), observed().keySet());
		assertEquals("without the uncertain evidence", 0.1450, belief("X", 0), 0.0005);
	}

	private void somebodyElsePropagates(String node, float... numbers) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			node(node).addLikeliHood(numbers);
			window.getController().getSENController().propagate();
		});
		runQueued();
	}

	/** Beliefs took it for evidence that somebody had taken back. */
	@Test
	public void uncertainEvidenceThatAnotherReplacedStaysObserved() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		somebodyElsePropagates("X", 0.8f, 0.2f);
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		somebodyElsePropagates("X", 0.3f, 0.7f);
		click("S", 0);
		somebodyElsePropagates("B", 0.6f, 0.4f);
		Map<TreeVariable, Observation> all = new HashMap<TreeVariable, Observation>();
		all.put(node("X"), Observation.uncertain(0.3f, 0.7f));
		all.put(node("S"), Observation.is(0));
		all.put(node("B"), Observation.uncertain(0.6f, 0.4f));
		assertEquals(all, observed());
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().update());
		runQueued();
		assertEquals(all, beliefs().getUpdates().getCounted());
		assertEquals(all, beliefs().getUpdates().getHeld());
	}

	@Test
	public void undoPutsReplacedUncertainEvidenceIntoTheNetworkAgain() throws Throwable {
		open(load(ASIA));
		seeBeliefs();
		somebodyElsePropagates("X", 0.8f, 0.2f);
		int nodes = window.getSingleEntityNetwork().getNodeCount();
		EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
		somebodyElsePropagates("X", 0.3f, 0.7f);
		assertEquals(nodes - 1, window.getSingleEntityNetwork().getNodeCount());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		runQueued();
		assertEquals(Collections.singletonMap(node("X"), Observation.uncertain(0.8f, 0.2f)), observed());
		assertFalse(beliefs().getUpdates().isOutOfDate());
		assertEquals("a copy has the evidence", nodes, window.getSingleEntityNetwork().getNodeCount());
	}

	// ---- pictures

	/** For the pull request, next to the page's picture 04. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : looks()) {
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			picture(look, "35-");
			click("A", 0);
			click("X", 0);
			click("D", 0);
			click("L", -1);
			picture(look, "");
			EdtTestSupport.runOnEdt(() -> nodeList().setAllOpen(true));
			picture(look, "14-");
			EdtTestSupport.runOnEdt(() -> beliefs().getUpdates().setAtOnce(false));
			click("D", 0);
			click("B", 0);
			picture(look, "waiting-");
		}
	}

	/** The light test for the dark pictures that only the nightly Build makes, see {@link #looks()}: cards, list and panel are painted, and dark. */
	@Test
	public void aDarkWindow() throws Throwable {
		FlatLaf look = new FlatDarkLaf();
		open("new", look, load(ASIA));
		EdtTestSupport.runOnEdt(() -> {
			frame.setSize(1280, 800);
			frame.validate();
		});
		seeBeliefs();
		click("X", 0);
		click("L", -1);
		picture(look, "");
		EdtTestSupport.runOnEdt(() -> {
			for (JComponent part : new JComponent[] {beliefs().getCanvas(), nodeList(), beliefs().getDetails()}) {
				assertTrue(part.getClass() + " shows", part.isShowing() && part.getWidth() > 0 && part.getHeight() > 0);
				BufferedImage image = paint(part);
				int dark = 0, light = 0;
				for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) {
					int brightness = (pixel >> 16 & 0xff) + (pixel >> 8 & 0xff) + (pixel & 0xff);
					dark += brightness < 3 * 80 ? 1 : 0;
					light += brightness > 3 * 150 ? 1 : 0;
				}
				assertTrue(part.getClass() + " is dark: " + dark, dark > 0.7 * image.getWidth() * image.getHeight());
				assertTrue(part.getClass() + " has light text", light > 50);
			}
		});
	}

	/** The first move, and a card that was moved in rows, for the pull request. */
	@Test
	public void picturesOfAMove() throws Throwable {
		for (String name : new String[] {"asia", "Football"}) {
			closeProgram();
			FlatLaf look = name.equals("asia") ? new FlatLightLaf() : new FlatDarkLaf();
			open("new", look, load("examples/bn/net/" + name + ".net"));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			if (name.equals("asia")) {
				drag("X", -1, -60, 20);
			} else {
				drag(window.getSingleEntityNetwork().getNodes().get(0).getName(), -1, 60, 25);
			}
			picture(look, "moved-" + name + "-");
		}
	}

	/** The card, the panel and a screen reader say that a state was ruled out. */
	@Test
	public void aRuledOutStateShowsOnTheCard() throws Throwable {
		open(seasons());
		seeBeliefs();
		sayNot(1);
		sayNot(2);
		EdtTestSupport.runOnEdt(() -> {
			Node season = node("Season");
			beliefs().choose(season);
			BeliefCanvas canvas = beliefs().getCanvas();
			String sentence = ((WrappedText) find(beliefs().getDetails(), "whatChanged")).getText();
			assertTrue("the state that changed most among the others: " + sentence, sentence.contains("s5"));
			String heard = null;
			for (int row = 0; row < 5 && (heard == null || !heard.contains("s1")); row++) {
				key(canvas, KeyEvent.VK_DOWN, 0);
				heard = canvas.getAccessibleContext().getAccessibleDescription();
			}
			assertTrue(heard, heard.endsWith("s1 " + window.getPercentText().format(0) + ", " + GuiWords.of("nodeRuledOut")));
			Rectangle box = canvas.boxOf(season);
			assertTrue("the outline is green", paintsWith(canvas, new Rectangle(box.x, box.y + 20, 3, 20), CanvasPalette.current().observed()));
			assertFalse("no row is green", paintsWith(canvas, new Rectangle(box.x + 8, box.y + NodeStyle.HEADER_HEIGHT + 2, box.width - 16,
					box.height - NodeStyle.HEADER_HEIGHT - 8), CanvasPalette.current().observed()));
			beliefs().getUpdates().setAtOnce(false);
		});
		sayNot(3);
		EdtTestSupport.runOnEdt(() -> {
			Rectangle box = beliefs().getCanvas().boxOf(node("Season"));
			assertFalse("not counted yet", paintsWith(beliefs().getCanvas(), new Rectangle(box.x, box.y + 20, 3, 20),
					CanvasPalette.current().observed()));
		});
	}

	/** @return whether a part of the canvas, in its own coordinates, has a pixel of this colour */
	private static boolean paintsWith(BeliefCanvas canvas, Rectangle part, Color color) {
		BufferedImage image = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		canvas.printAll(g);
		g.dispose();
		Point2D from = canvas.toView(new Point2D.Double(part.x, part.y)), to = canvas.toView(new Point2D.Double(part.getMaxX(), part.getMaxY()));
		for (int x = Math.max(0, (int) from.getX()); x < Math.min(image.getWidth(), to.getX()); x++) {
			for (int y = Math.max(0, (int) from.getY()); y < Math.min(image.getHeight(), to.getY()); y++) {
				if ((image.getRGB(x, y) & 0xFFFFFF) == (color.getRGB() & 0xFFFFFF)) {
					return true;
				}
			}
		}
		return false;
	}

	/** An update can change the number of the state that has the focus, and take its row away. */
	@Test
	public void theFocusFollowsAnUpdate() throws Throwable {
		open(seasons());
		seeBeliefs();
		TreeVariable season = node("Season");
		BeliefCanvas canvas = beliefs().getCanvas();
		EdtTestSupport.runOnEdt(() -> {
			beliefs().choose(season);
			for (int row = 0; row < 5; row++) {
				key(canvas, KeyEvent.VK_DOWN, 0);
			}
		});
		String before = canvas.getAccessibleContext().getAccessibleDescription();
		int focused = Integer.parseInt(before.replaceAll(".*: s(\\d) .*", "$1"));
		sayNot(5);
		String after = canvas.getAccessibleContext().getAccessibleDescription();
		assertTrue(after, after.contains(": s" + focused + " "));
		assertTrue("the new number: " + after, after.contains(window.getPercentText().format(belief("Season", focused))));
		assertFalse(after.equals(before));
		EdtTestSupport.runOnEdt(() -> beliefs().clear());
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> beliefs().observe(season, Observation.is(0))); // the least likely one, which had no row
		await(() -> !beliefs().getUpdates().isRunning());
		EdtTestSupport.runOnEdt(() -> key(canvas, KeyEvent.VK_SPACE, 0, true));
		await(() -> !beliefs().getUpdates().isRunning());
		assertEquals("the state with the focus has no row any more", Observation.is(0), observed().get(season));
	}

	/** Two and three states ruled out, for the pull request. */
	@Test
	public void picturesOfStatesRuledOut() throws Throwable {
		for (int count = 2; count < 4; count++) {
			closeProgram();
			FlatLaf look = count == 2 ? new FlatLightLaf() : new FlatDarkLaf();
			open("new", look, seasons());
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1100, 700);
				frame.validate();
			});
			seeBeliefs();
			for (int state = 1; state <= count; state++) {
				sayNot(state);
			}
			EdtTestSupport.runOnEdt(() -> beliefs().choose(node("Season")));
			picture(look, "ruled-out-" + count + "-");
		}
	}

	/**
	 * The looks of the pictures: light in a Build, light and dark in the nightly one (#4583, as in #3624). {@link #aDarkWindow()} is dark in each
	 * Build. For the pictures of a pull request: <code>mvn test -Dtest=NetworkBeliefsTest -Dunbbayes.test.full=true</code>.
	 */
	private static FlatLaf[] looks() {
		boolean all = "schedule".equals(System.getenv("GITHUB_EVENT_NAME")) || Boolean.getBoolean("unbbayes.test.full");
		return all ? new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()} : new FlatLaf[] {new FlatLightLaf()};
	}

	private void picture(FlatLaf look, String name) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			frame.validate();
			beliefs().getCanvas().zoomToFit(1);
			BufferedImage image = new BufferedImage(2 * window.getWidth(), 2 * window.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(2, 2);
			window.printAll(g);
			if (MenuSelectionManager.defaultManager().getSelectedPath().length > 0) { // an open menu isn't a part of the window
				Component menu = MenuSelectionManager.defaultManager().getSelectedPath()[0].getComponent();
				Point at = SwingUtilities.convertPoint(menu, 0, 0, window);
				g.translate(at.x, at.y);
				menu.printAll(g);
			}
			g.dispose();
			File folder = new File("target/screenshots");
			folder.mkdirs();
			ImageIO.write(image, "png", new File(folder, "beliefs-" + name + (look.isDark() ? "dark-" : "light-")
					+ Locale.getDefault().getLanguage() + ".png"));
		});
	}

	private static final class GuiWords {
		private static String of(String key) {
			return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName())
					.getString(key);
		}
	}
}
