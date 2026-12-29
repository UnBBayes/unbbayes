package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.controller.Observation;
import unbbayes.draw.CanvasZoom;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;

/** The cards of <i>Beliefs</i> in the network window of Core 5.0 (#2989, part 3). */
public class NetworkBeliefsTest {

	private static final String ASIA = "examples/bn/net/asia.net";

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private String styleBefore;
	private LookAndFeel lookBefore;

	@Before
	public void setUp() {
		assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		styleBefore = System.getProperty(WindowStyle.PROPERTY);
		lookBefore = UIManager.getLookAndFeel();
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
		EdtTestSupport.runOnEdt(() -> {
			if (frame != null) {
				frame.dispose();
			}
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(null);
			UIManager.setLookAndFeel(lookBefore);
		});
	}

	private void open(String style, FlatLaf look, ProbabilisticNetwork network) throws Throwable {
		System.setProperty(WindowStyle.PROPERTY, style);
		EdtTestSupport.runOnEdt(() -> {
			FlatLaf.setGlobalExtraDefaults(Theme.uiOverrides(look.isDark(), WindowStyle.current()));
			UIManager.setLookAndFeel(look);
			frame = new MainController().getScreen();
			frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
			window = new NetworkWindow(network);
			frame.addWindow(window);
			window.setVisible(true);
			frame.validate();
		});
		EdtTestSupport.settle();
		EdtTestSupport.settle();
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
		while (!yes[0]) {
			assertTrue("in time", System.currentTimeMillis() < deadline);
			EdtTestSupport.runOnEdt(() -> yes[0] = question.ask());
			Thread.sleep(5);
		}
		EdtTestSupport.settle();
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
			Rectangle box = canvas.boxOf(node(node));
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
			assertSame(beliefs(), window.getNetWindowCompilation().getCenterPanel().getRightComponent());
			for (Node node : window.getSingleEntityNetwork().getNodes()) {
				assertTrue(node.getName(), beliefs().getCanvas().shows(node));
			}
			assertNotNull(find(window.getNetWindowCompilation(), "beliefsHeader"));
			assertFalse("nothing to clear", named(window, "clearEvidence").isEnabled());
			named(window, "beliefsToModel").doClick(0);
			assertFalse(window.isCompiled());
			assertFalse(beliefs().isOpen());
			assertTrue("the canvas of Model is there", window.getJspGraph().isShowing());
		});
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

	/** Decisions come with #2990; until then the new window shows them as today. */
	@Test
	public void aNetworkWithDecisionsShowsAsToday() throws Throwable {
		open(load("examples/bn/net/oil-wildcatter.net"));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertSame(window.getJspGraph(), window.getNetWindowCompilation().getCenterPanel().getRightComponent());
			assertTrue(window.getNetWindowCompilation().getJtbCompilation().isShowing());
		});
	}

	/** Such as the panel that LPE's algorithm puts in the place of the canvas. */
	@Test
	public void aPlugInsAlgorithmShowsAsToday() throws Throwable {
		open(load(ASIA));
		EdtTestSupport.runOnEdt(() -> window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() { }));
		seeBeliefs();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm());
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("and Core's algorithm brings the cards", beliefs().isOpen());
			assertTrue(beliefs().isShowing());
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() { });
		});
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertFalse(beliefs().isOpen());
			assertTrue(window.getJspGraph().isShowing());
		});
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
		assertEquals(GuiWords.of("beliefsNotCounted"), window.getStatus().getText());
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
		EdtTestSupport.settle();
		assertEquals(2, observed().size());
		assertEquals(1, belief("A", 0), 1e-6);
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		assertEquals("it is a step like any other", Collections.singleton(node("X")), observed().keySet());
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().initialize());
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
		assertEquals(Collections.singleton(node("X")), observed().keySet());
		assertNotNull(observed().get(node("X")).getLikelihood());
		click("A", 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(2, observed().size());
			assertTrue(beliefs().isOpen());
			window.getEvidenceTree().updateTree(false); // as someone else would
		});
		EdtTestSupport.settle();
		assertEquals("nothing new, so no step", 2, observed().size());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		assertEquals(Collections.singleton(node("X")), observed().keySet());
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
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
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
		EdtTestSupport.settle();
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
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() { });
		});
		EdtTestSupport.settle();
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

	// ---- pictures

	/** For the pull request, next to the page's picture 04. */
	@Test
	public void pictures() throws Throwable {
		for (FlatLaf look : new FlatLaf[] {new FlatLightLaf(), new FlatDarkLaf()}) {
			if (frame != null) {
				EdtTestSupport.runOnEdt(() -> frame.dispose());
				EdtTestSupport.settle();
			}
			open("new", look, load(ASIA));
			EdtTestSupport.runOnEdt(() -> {
				frame.setSize(1280, 800);
				frame.validate();
			});
			seeBeliefs();
			click("A", 0);
			click("X", 0);
			click("D", 0);
			click("L", -1);
			EdtTestSupport.runOnEdt(() -> {
				frame.validate();
				beliefs().getCanvas().zoomToFit(1);
				BufferedImage image = new BufferedImage(2 * window.getWidth(), 2 * window.getHeight(), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(2, 2);
				window.printAll(g);
				g.dispose();
				File folder = new File("target/screenshots");
				folder.mkdirs();
				ImageIO.write(image, "png", new File(folder, "beliefs-" + (look.isDark() ? "dark-" : "light-")
						+ Locale.getDefault().getLanguage() + ".png"));
			});
		}
	}

	private static final class GuiWords {
		private static String of(String key) {
			return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName())
					.getString(key);
		}
	}
}
