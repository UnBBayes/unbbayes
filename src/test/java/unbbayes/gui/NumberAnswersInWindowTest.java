package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.tree.DefaultMutableTreeNode;

import org.apache.commons.math3.distribution.NormalDistribution;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.NumberAnswer;
import unbbayes.controller.WindowAnswer;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeState;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericEvidence;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/** What a compiled window says about numbers, on the cards and in the list of nodes (#4031, part A1). */
public class NumberAnswersInWindowTest {

	private static final List<String> YES_NO = Arrays.asList("yes", "no");

	private Locale before;
	private ProbabilisticNetwork network = new ProbabilisticNetwork("machine");
	private NetworkWindow window;

	@Before
	public void setUp() {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		before = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
		if (before != null) {
			Locale.setDefault(before);
		}
	}

	private ProbabilisticNode add(String name, List<String> states, Node... parents) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		states.forEach(node::appendState);
		node.getProbabilityFunction().addVariable(node);
		node.setPosition(100 + 300 * (network.getNodeCount() % 3), 60 + 160 * network.getNodeCount());
		network.addNode(node);
		for (Node parent : parents) {
			try {
				network.addEdge(new Edge(parent, node));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		}
		return node;
	}

	private ProbabilisticNode yesNo(String name, double yes) {
		ProbabilisticNode node = add(name, YES_NO);
		PotentialTable table = node.getProbabilityFunction();
		table.setValue(0, (float) yes);
		table.setValue(1, (float) (1 - yes));
		return node;
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = ((ProbabilisticNode) parent).getNumericPart();
			if (part != null && part.isNumeric()) {
				numbers.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), YES_NO);
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private ProbabilisticNode number(String name, NumericType type, String text, int steps, Node... parents) {
		ProbabilisticNode node = add(name, Arrays.asList("not computed"), parents);
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types(parents)),
				Collections.<Double>emptyList(), steps));
		return node;
	}

	private ProbabilisticNode child(String name, String text, Node... parents) {
		ProbabilisticNode node = add(name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	private void open() throws Throwable {
		NumericTables.compute(network);
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
	}

	private void propagate() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.getController().propagate());
	}

	private WindowAnswer answer() {
		return window.getController().getSENController().getAnswer();
	}

	/** What the list of nodes says under a node. */
	private List<String> rows(String name) throws Throwable {
		List<String> rows = new ArrayList<String>();
		EdtTestSupport.runOnEdt(() -> {
			DefaultMutableTreeNode root = (DefaultMutableTreeNode) window.getEvidenceTree().getModel().getRoot();
			for (int i = 0; i < root.getChildCount(); i++) {
				DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
				for (int j = 0; row.toString().equals(name) && j < row.getChildCount(); j++) {
					rows.add(row.getChildAt(j).toString());
				}
			}
		});
		return rows;
	}

	private UShape card(Node node) {
		for (Component each : window.getGraphPane().getComponents()) {
			if (each instanceof UShape && ((UShape) each).getNode() == node) {
				return (UShape) each;
			}
		}
		throw new AssertionError("no card");
	}

	/** Compares with a calculation of its own, on a copy. @param soft the weights of likelihood evidence, or null */
	private void assertSame(ProbabilisticNode number, Node found, float... soft) {
		NumericEvidence evidence = NumericEvidence.of(network(), Collections.<ProbabilisticNode, NumericFinding>emptyMap());
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		if (soft.length > 0) {
			((TreeVariable) evidence.copyOf(found)).addLikeliHood(soft);
		} else if (found != null) {
			((TreeVariable) evidence.copyOf(found)).addFinding(0);
		}
		algorithm.propagate();
		NumericSummary expected = evidence.summary(number);
		NumberAnswer shown = answer().getNumber(number);
		assertEquals(expected.average(), shown.getAverage(), 1e-4);
		assertEquals(expected.between(0.9)[0].getValue(), shown.getNineOfTen()[0].getValue(), 1e-3);
		assertEquals(expected.between(0.9)[1].getValue(), shown.getNineOfTen()[1].getValue(), 1e-3);
		assertEquals(expected.getPrecision().isExact(), shown.isExact());
	}

	/** Without the nodes that the window added for likelihood evidence. */
	private ProbabilisticNetwork network() {
		if (network.getOwnNodes().size() == network.getNodeCount()) {
			return network;
		}
		throw new AssertionError("compare before the evidence is entered");
	}

	@Test
	public void theMachine() throws Throwable {
		ProbabilisticNode faulty = yesNo("Faulty", 0.1);
		ProbabilisticNode load = number("Load", NumericType.REAL.withUnit("kW"), "normal(60, 15)", 32);
		ProbabilisticNode heat = number("Temperature", NumericType.REAL.withUnit("\u00b0C"),
				"case { Faulty = yes -> normal(40 + 0.9 * Load, 8); else -> normal(40 + 0.5 * Load, 5) }", 32, faulty, load);
		ProbabilisticNode alarm = child("Alarm", "case { Temperature >= 90 -> yes; else -> no }", heat);
		open();

		assertEquals("an exact number has no sign", Arrays.asList("average: 60.0 kW", "9 of 10 cases: 35 to 85 kW"), rows("Load"));
		List<String> hot = rows("Temperature");
		assertEquals(2, hot.size());
		assertTrue(hot.toString(), hot.get(0).matches("average: \u2248 72\\.\\d \u00b0C"));
		assertTrue(hot.toString(), hot.get(1).matches("9 of 10 cases: \u2248 \\d+ to \\d+ \u00b0C"));
		assertEquals("states keep their rows", 2, rows("Alarm").size());
		assertFalse(answer().isApproximate(load));
		assertTrue(answer().isApproximate(alarm));
		assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith(" \u00b7 \u2248 is close, not exact"));
		assertSame(heat, null);

		UShape card = card(heat);
		assertEquals(NodeCardSize.NUMBER_HEIGHT, card.getHeight());
		for (Component each : card.getComponents()) {
			assertFalse("no row for a step", each instanceof UShapeState);
		}

		double low = answer().getNumber(heat).getLow();
		EdtTestSupport.runOnEdt(() -> alarm.addFinding(0));
		NumberAnswer waiting = answer().getNumber(heat);
		propagate();
		assertTrue("a finding counts once it is calculated", waiting != answer().getNumber(heat));
		assertTrue(answer().getNumber(heat).getAverage() > 90);
		assertSame(heat, alarm);
		assertSame(load, alarm);
		assertLoadIsDrawnWithoutJumps(answer().getNumber(load));
		NumberAnswer drawn = answer().getNumber(heat);
		for (int i = 0; i < drawn.getValues().length; i++) {
			double piece = drawn.getValues()[1] - drawn.getValues()[0];
			assertTrue("nothing below 90", drawn.getValues()[i] >= 90 - piece || drawn.getHeights()[i] == 0);
			assertTrue("the jump at 90 stays", drawn.getValues()[i] < 90 + piece || drawn.getValues()[i] > 95 || drawn.getHeights()[i] > 0.5);
		}
		assertEquals("the picture stays where it is", low, answer().getNumber(heat).getLow(), 0);

		EdtTestSupport.runOnEdt(() -> window.getController().initialize());
		assertEquals(Arrays.asList("average: 60.0 kW", "9 of 10 cases: 35 to 85 kW"), rows("Load"));
		assertEquals(hot, rows("Temperature"));
	}

	/** The curve of Load with the alarm, compared with the formulas: its density times the chance of 90 or more (#4037). */
	private static void assertLoadIsDrawnWithoutJumps(NumberAnswer load) {
		NormalDistribution one = new NormalDistribution(null, 0, 1);
		double[] at = load.getValues();
		double[] heights = load.getHeights();
		double[] right = new double[at.length];
		for (int i = 0; i < at.length; i++) {
			double z = (at[i] - 60) / 15;
			right[i] = Math.exp(-z * z / 2) * (0.1 * one.cumulativeProbability((40 + 0.9 * at[i] - 90) / 8)
					+ 0.9 * one.cumulativeProbability((40 + 0.5 * at[i] - 90) / 5));
		}
		double top = Arrays.stream(right).max().getAsDouble();
		double highest = 0;
		double lowestSince = 1;
		for (int i = 0; i < at.length; i++) {
			assertEquals("at " + at[i], right[i] / top, heights[i], 0.05);
			highest = Math.max(highest, heights[i]);
			lowestSince = highest < 1 ? 1 : Math.min(lowestSince, heights[i]); // after the top, which is 1
			// the line bends where two steps meet, so a rise that is too small to see, 1 % of the height, is no hill
			assertTrue("no second hill at " + at[i], highest < 1 || heights[i] < lowestSince + 0.01);
		}
	}

	/** Its node is in the window's network and not in the one that was compiled. */
	@Test
	public void likelihoodEvidence() throws Throwable {
		ProbabilisticNode faulty = yesNo("Faulty", 0.1);
		ProbabilisticNode heat = number("Heat", NumericType.REAL, "case { Faulty = yes -> normal(85, 10); else -> normal(60, 5) }", 16, faulty);
		open();
		// P(yes) = 0.1 * 0.9 / (0.1 * 0.9 + 0.9 * 0.1) = 0.5
		EdtTestSupport.runOnEdt(() -> faulty.addLikeliHood(new float[] { 0.9f, 0.1f }));
		propagate();
		assertEquals("average: 72.5", rows("Heat").get(0));
		assertEquals(72.5, answer().getNumber(heat).getAverage(), 1e-4);
	}

	@Test
	public void sharesHaveFlatSteps() throws Throwable {
		ProbabilisticNode age = number("Age", NumericType.REAL.withUnit("years"), "bins { 0..5: 0.3, 5..10: 0.4, 10..20: 0.3 }", 32);
		open();
		NumberAnswer shown = answer().getNumber(age);
		assertEquals(NumberAnswer.Kind.STEPS, shown.getKind());
		assertEquals(Arrays.asList("most likely: 5 to 10, 40.0%"), rows("Age"));
		assertEquals("5 to 10: 40.0%", NumberTexts.caption(shown));
		assertEquals("as high as it is probable for its width", 0.375, shown.getHeights()[2], 1e-6);
	}

	/** 2,500 combinations of two numbers. */
	@Test
	public void aLongCalculationComesLater() throws Throwable {
		ProbabilisticNode a = number("A", NumericType.REAL, "normal(0, 1)", 50);
		ProbabilisticNode b = number("B", NumericType.REAL, "normal(0, 1)", 50);
		ProbabilisticNode sum = number("Sum", NumericType.REAL, "normal(A + B + 10, 1)", 32, a, b);
		open();
		long end = System.currentTimeMillis() + 60000;
		while ((answer().getNumber(sum) == null || !answer().getNumber(sum).isComplete()) && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		assertNotNull(answer().getNumber(sum));
		assertTrue(answer().getNumber(sum).isComplete());
		assertEquals(10, answer().getNumber(sum).getAverage(), 0.01);
		List<String> rows = rows("Sum"); // on the interface thread, so after the tree was told
		assertTrue(rows.toString(), rows.get(0).startsWith("average: \u2248 10.0"));
		assertTrue(rows.toString(), rows.get(1).startsWith("9 of 10 cases: \u2248 7 to 13"));
	}

	@Test
	public void aRowOfANumberIsNoState() throws Throwable {
		ProbabilisticNode heat = number("Heat", NumericType.REAL, "normal(60, 5)", 8);
		open();
		EdtTestSupport.runOnEdt(() -> window.getEvidenceTree().selectTreeItemByState(heat, heat.getStateAt(0)));
		assertFalse(heat.hasEvidence());
		assertFalse(EvidenceTree.takesLikelihood(heat));
	}

	@Test
	public void withoutANumberNothingChanges() throws Throwable {
		ProbabilisticNode faulty = yesNo("Faulty", 0.1);
		open();
		assertNull(answer().getNumber(faulty));
		assertFalse(answer().isAnyApproximate());
		assertFalse(window.getStatus().getText().contains("\u2248"));
		assertEquals(Arrays.asList("yes: 10", "no: 90"), rows("Faulty"));
	}

	/** It draws in both themes, and the picture isn't empty. */
	@Test
	public void theCardIsPainted() throws Throwable {
		ProbabilisticNode count = number("Stops", NumericType.whole(0, 8), "uniform(0, 3)", 16);
		open();
		EdtTestSupport.runOnEdt(() -> {
			UShape card = card(count);
			BufferedImage image = new BufferedImage(card.getWidth(), card.getHeight(), BufferedImage.TYPE_INT_RGB);
			card.printAll(image.createGraphics());
			int accent = unbbayes.draw.CanvasPalette.current().accent().getRGB();
			int found = 0;
			for (int x = 0; x < image.getWidth(); x++) {
				for (int y = 0; y < image.getHeight(); y++) {
					found += image.getRGB(x, y) == accent ? 1 : 0;
				}
			}
			assertTrue("bars: " + found, found > 500);
		});
	}
}
