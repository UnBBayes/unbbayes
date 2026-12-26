package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** What is believed about a number inside its bins, compared with direct integration (#2803, part 4c). */
public class NumericSummaryTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final Map<ProbabilisticNode, NumericFinding> NOTHING = Collections.emptyMap();

	private ProbabilisticNetwork network = new ProbabilisticNetwork("summary");

	private <T extends Node> T add(T node, String name, List<String> states, Node... parents) {
		node.setName(name);
		states.forEach(node::appendState);
		if (node instanceof IRandomVariable) {
			((PotentialTable) ((IRandomVariable) node).getProbabilityFunction()).addVariable(node);
		}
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

	private static void set(Node node, double... cells) {
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		for (int i = 0; i < cells.length; i++) {
			table.setValue(i, (float) cells[i]);
		}
	}

	private ProbabilisticNode yesNo(String name, double yes) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, YES_NO);
		set(node, yes, 1 - yes);
		return node;
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numbers = new HashMap<String, NumericType>();
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = parent instanceof ProbabilisticNode ? ((ProbabilisticNode) parent).getNumericPart() : null;
			if (part != null) {
				numbers.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), YES_NO);
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private ProbabilisticNode number(String name, NumericType type, String text, List<Double> edges, int bins, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, Arrays.asList("not computed"), parents);
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types(parents)), edges, bins));
		return node;
	}

	private ProbabilisticNode real(String name, String text, int bins, Node... parents) {
		return number(name, NumericType.REAL, text, Collections.<Double>emptyList(), bins, parents);
	}

	private ProbabilisticNode child(String name, String text, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	/** Calculates with values and ranges of numbers and, for other nodes, the state that was found. */
	private NumericSummary summary(ProbabilisticNode node, Map<ProbabilisticNode, NumericFinding> findings, Object... states) {
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		for (int i = 0; i < states.length; i += 2) {
			((TreeVariable) evidence.copyOf((Node) states[i])).addFinding((Integer) states[i + 1]);
		}
		algorithm.propagate();
		evidence.check(algorithm);
		NumericSummary summary = evidence.summary(node);
		if (findings.get(node) == null) { // at the edges it says what the engine says
			double[] beliefs = evidence.beliefs(node);
			BinEdges edges = node.getNumericPart().getEdges();
			double sum = 0;
			for (int i = 0; i < beliefs.length; i++) {
				assertEquals("below " + edges.getEdge(i), sum, summary.below(edges.getEdge(i)), 2e-6);
				sum += beliefs[i];
			}
		}
		return summary;
	}

	/** Without evidence, or with evidence that changes only at edges somebody wrote, the picture is the same as {@link NumericSummary#below}. */
	private static void drawnAsBelow(String what, NumericSummary summary, double low, double step, int pieces) {
		double[] at = new double[pieces + 1];
		for (int i = 0; i <= pieces; i++) {
			at[i] = low + i * step;
		}
		double[] drawn = summary.drawnBetween(at);
		assertEquals(pieces, drawn.length);
		for (int i = 0; i < pieces; i++) {
			assertEquals(what + ": from " + at[i], summary.below(at[i + 1]) - summary.below(at[i]), drawn[i], 2e-5);
		}
	}

	private static double normal(double x, double mean, double sd) {
		return Math.exp(-0.5 * (x - mean) * (x - mean) / sd / sd) / sd / Math.sqrt(2 * Math.PI);
	}

	/** Compares with the integral of a function that is in proportion to the density. */
	private static void check(String what, NumericSummary summary, double low, double high, DoubleUnaryOperator density, double error,
			double chanceError, double... limits) {
		int count = 400000;
		double step = (high - low) / count;
		double[] below = new double[count + 1];
		double sum = 0;
		for (int i = 0; i < count; i++) {
			double x = low + (i + 0.5) * step;
			double each = density.applyAsDouble(x);
			sum += each * x;
			below[i + 1] = below[i] + each;
		}
		double all = below[count];
		assertEquals(what + ": average", sum / all, summary.average(), error);
		double[] ends = values(summary.between(0.9));
		for (int side = 0; side < 2; side++) {
			int at = Arrays.binarySearch(below, all * (side == 0 ? 0.05 : 0.95));
			assertEquals(what + ": end " + side + " of 9 in 10", low + (at < 0 ? -at - 1 : at) * step, ends[side], error);
		}
		for (double limit : limits) {
			double right = below[(int) Math.round((limit - low) / step)] / all;
			assertEquals(what + ": below " + limit, right, summary.below(limit), chanceError);
			assertEquals(what + ": from " + limit, 1 - right, summary.chanceFrom(limit), chanceError);
		}
	}

	/** Every row's shape is known, so nothing is lost inside a bin, however few there are. */
	@Test
	public void aMachine() {
		for (int bins : new int[] { 3, 8, 32 }) {
			network = new ProbabilisticNetwork("summary");
			ProbabilisticNode faulty = yesNo("Faulty", 0.1);
			ProbabilisticNode heat = real("Heat", "case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", bins, faulty);
			ProbabilisticNode alarm = child("Alarm", "case { Heat >= 90 -> true; else -> false }", heat);
			NumericTables.compute(network);
			DoubleUnaryOperator density = x -> 0.1 * normal(x, 85, 10) + 0.9 * normal(x, 60, 5);
			drawnAsBelow("nothing observed", summary(heat, NOTHING), 20, 0.7, 160);
			drawnAsBelow("alarm", summary(heat, NOTHING, alarm, 0), 20, 0.7, 160);
			drawnAsBelow("range", summary(heat, Collections.singletonMap(heat, NumericFinding.range(80, 92))), 20, 0.7, 160);
			check("nothing observed", summary(heat, NOTHING), 0, 200, density, 0.002, 1e-5, 20, 58, 90, 110, 130);
			check("alarm", summary(heat, NOTHING, alarm, 0), 0, 200, x -> x < 90 ? 0 : density.applyAsDouble(x), 0.002, 1e-5, 85, 95, 110);
			check("range", summary(heat, Collections.singletonMap(heat, NumericFinding.range(80, 92))), 0, 200,
					x -> x < 80 || x > 92 ? 0 : density.applyAsDouble(x), 0.002, 1e-5, 79, 81, 91, 93);
			check("not faulty, from 115", summary(heat, Collections.singletonMap(heat,
					NumericFinding.range(115, Double.POSITIVE_INFINITY)), faulty, 1), 100, 130, x -> x < 115 ? 0 : normal(x, 60, 5), 0.002,
					1e-4, 114, 115.2, 116);
			// 60 standard deviations out a density is 0, but not its logarithm. The mean of such a tail is z + 1 / z - 2 / z^3
			NumericSummary far = summary(heat, Collections.singletonMap(heat, NumericFinding.range(360, Double.POSITIVE_INFINITY)), faulty, 1);
			assertEquals(60 + 5 * (60 + 1 / 60.0 - 2 / 216000.0), far.average(), 1e-3);
			assertEquals(1 - Math.exp(-60 * 0.02 - 0.0002), far.below(360.1), 1e-3);
			drawnAsBelow("60 standard deviations out", far, 359.8, 0.1, 20);
			far = summary(heat, Collections.singletonMap(heat, NumericFinding.range(Double.NEGATIVE_INFINITY, -240)), faulty, 1);
			assertEquals(60 - 5 * (60 + 1 / 60.0 - 2 / 216000.0), far.average(), 1e-3);
		}
	}

	/** Evidence below a number changes from step to step. Then the picture has no jumps, and {@link NumericSummary#below} has (#4037). */
	@Test
	public void thePictureHasNoJumps() {
		ProbabilisticNode load = real("Load", "normal(60, 15)", 32);
		ProbabilisticNode heat = real("Heat", "normal(0.5 * Load + 40, 5)", 32, load);
		ProbabilisticNode alarm = child("Alarm", "case { Heat >= 80 -> true; else -> false }", heat);
		NumericTables.compute(network);
		NumericSummary summary = summary(load, NOTHING, alarm, 0);
		org.apache.commons.math3.distribution.NormalDistribution one = new org.apache.commons.math3.distribution.NormalDistribution(null, 0, 1);
		double[] at = new double[241];
		double[] right = new double[240];
		double sum = 0;
		for (int i = 0; i <= 240; i++) {
			at[i] = 30 + i * 0.5;
			double middle = at[i] + 0.25;
			if (i < 240) {
				right[i] = normal(middle, 60, 15) * one.cumulativeProbability((0.5 * middle - 40) / 5);
				sum += right[i];
			}
		}
		double top = Arrays.stream(right).max().getAsDouble() / sum;
		double[] drawn = summary.drawnBetween(at);
		double worst = 0;
		double worstBelow = 0;
		for (int i = 0; i < 240; i++) {
			worst = Math.max(worst, Math.abs(drawn[i] - right[i] / sum) / top);
			worstBelow = Math.max(worstBelow, Math.abs(summary.below(at[i + 1]) - summary.below(at[i]) - right[i] / sum) / top);
		}
		assertTrue("largest error, in parts of the highest point: " + worst + ", with below: " + worstBelow, worst < 0.03 && worstBelow > 0.08);
	}

	/** Steps that somebody asked for make the calculation finer. The picture goes on smoothly across them, but not across a limit. */
	@Test
	public void whereThePictureCanJump() {
		List<Double> user = IntStream.rangeClosed(106, 140).mapToObj(Double::valueOf).collect(Collectors.toList());
		ProbabilisticNode heat = number("Heat", NumericType.REAL, "normal(80, 10)", user, 60);
		ProbabilisticNode reading = real("Reading", "normal(Heat, 2)", 8, heat);
		NumericTables.compute(network);
		Map<ProbabilisticNode, NumericFinding> observed = Collections.singletonMap(reading, NumericFinding.value(130));
		double[] right = drawn(x -> normal(x, 80, 10) * normal(130, x, 2));
		double[] drawn = drawn(summary(heat, observed));
		assertEquals("one hill", 1, hills(drawn));
		assertTrue("largest error: " + worst(drawn, right), worst(drawn, right) < 0.08);

		ProbabilisticNode alarm = child("Alarm", "case { Heat >= 129 -> true; else -> false }", heat);
		NumericTables.compute(network);
		right = drawn(x -> x < 129 ? 0 : normal(x, 80, 10) * normal(130, x, 2));
		drawn = drawn(summary(heat, observed, alarm, 0));
		assertEquals("nothing below the limit", 0, drawn[(129 - 110) * 4 - 1], 1e-9);
		assertTrue("largest error: " + worst(drawn, right), worst(drawn, right) < 0.12);
	}

	/** Where the line stops changes the picture only: the average, the chances and 9 of 10 are the same to the last digit. */
	@Test
	public void whereTheLineStopsChangesNoNumber() {
		List<Double> ends = Arrays.asList(4.0, 5.0, 6.0);
		List<Double> none = Collections.emptyList();
		NumericDistribution[] rows = { new UniformDistribution(0, 10, false) };
		double[] joint = { 0.1, 0.1, 0.5, 0.3 };
		NumericSummary own = new NumericSummary(BinEdges.of(NumericType.real(0, 10), none, ends, none), rows, joint, true, false,
				AnswerPrecision.EXACT);
		NumericSummary limits = new NumericSummary(BinEdges.of(NumericType.real(0, 10), ends, none, none), rows, joint, true, false,
				AnswerPrecision.EXACT);
		NumericSummary both = new NumericSummary(BinEdges.of(NumericType.real(0, 10), ends, ends, none), rows, joint, true, false,
				AnswerPrecision.EXACT);
		double[] at = IntStream.rangeClosed(0, 100).mapToDouble(i -> i / 10.0).toArray();
		assertEquals(limits.average(), own.average(), 0);
		for (double each : at) {
			assertEquals("below " + each, limits.below(each), own.below(each), 0);
			assertEquals("from " + each, limits.chanceFrom(each), own.chanceFrom(each), 0);
		}
		for (double share : new double[] { 0.5, 0.9 }) {
			assertArrayEquals(values(limits.between(share)), values(own.between(share)), 0);
		}
		assertArrayEquals("a limit that is an own end too is still a limit", limits.drawnBetween(at), both.drawnBetween(at), 0);
		assertEquals("at a limit the picture jumps", 5, limits.drawnBetween(at)[50] / limits.drawnBetween(at)[49], 1e-6);
		assertEquals("at an own end it doesn't", 1, own.drawnBetween(at)[50] / own.drawnBetween(at)[49], 0.15);
	}

	/** A table with a column for each step says something else for each, so the belief jumps at every end. */
	@Test
	public void thePictureJumpsWhereATableHasAColumnForEachStep() throws Exception {
		ProbabilisticNode x = number("X", NumericType.real(0, 40), "uniform(0, 40)", Arrays.asList(10.0, 20.0, 30.0), 4);
		ProbabilisticNode seen = yesNo("Seen", 0.5);
		network.addEdge(new Edge(x, seen));
		NumericTables.compute(network);
		float[] chances = { 0.1f, 0.9f, 0.8f, 0.2f, 0.3f, 0.7f, 0.6f, 0.4f };
		for (int i = 0; i < chances.length; i++) {
			seen.getProbabilityFunction().setValue(i, chances[i]);
		}
		drawnAsBelow("a table of its own", summary(x, NOTHING, seen, 0), 0, 1, 40);
	}

	/** @return 120 pieces from 110 to 140 */
	private static double[] drawn(NumericSummary summary) {
		return summary.drawnBetween(IntStream.rangeClosed(0, 120).mapToDouble(i -> 110 + i / 4.0).toArray());
	}

	private static double[] drawn(DoubleUnaryOperator density) {
		double[] all = IntStream.range(0, 120).mapToDouble(i -> density.applyAsDouble(110.125 + i / 4.0)).toArray();
		double sum = Arrays.stream(all).sum();
		return Arrays.stream(all).map(each -> each / sum).toArray();
	}

	private static double worst(double[] drawn, double[] right) {
		return IntStream.range(0, right.length).mapToDouble(i -> Math.abs(drawn[i] - right[i])).max().getAsDouble()
				/ Arrays.stream(right).max().getAsDouble();
	}

	private static int hills(double[] drawn) {
		double top = Arrays.stream(drawn).max().getAsDouble();
		return (int) IntStream.range(1, drawn.length - 1).filter(i -> drawn[i] > 0.01 * top && drawn[i] > drawn[i - 1] && drawn[i] >= drawn[i + 1]).count();
	}

	/** Far from its average, the belief in a step of a narrow distribution is too small for a float to keep its digits. */
	@Test
	public void thePictureOfANarrowDistribution() {
		ProbabilisticNode load = real("Load", "normal(60, 15)", 32);
		ProbabilisticNode heat = real("Heat", "normal(40 + 0.5 * Load, 0.047)", 32, load);
		NumericTables.compute(network);
		NumericSummary summary = summary(heat, NOTHING);
		double[] at = new double[241];
		for (int i = 0; i <= 240; i++) {
			at[i] = 45 + i * 0.2;
		}
		double[] drawn = summary.drawnBetween(at);
		for (int i = 0; i < 240; i++) {
			assertEquals("from " + at[i], summary.below(at[i + 1]) - summary.below(at[i]), drawn[i], 1e-6);
		}
	}

	@Test
	public void thePictureOfAnObservedValueAndOfShares() {
		ProbabilisticNode x = real("X", "normal(0, 1)", 8);
		ProbabilisticNode age = real("Age", "bins { 0..5: 0.3, 5..10: 0.7 }", 8);
		NumericTables.compute(network);
		double[] at = { 0, 1, 2, 3 };
		assertArrayEquals(new double[] { 0, 1, 0 }, summary(x, Collections.singletonMap(x, NumericFinding.value(1))).drawnBetween(at), 0);
		assertTrue(Double.isNaN(summary(age, NOTHING).drawnBetween(at)[0]));
	}

	/** A small chance keeps its digits: it isn't 1 minus something. */
	@Test
	public void aSmallChance() {
		ProbabilisticNode x = real("X", "normal(0, 1)", 32);
		NumericTables.compute(network);
		NumericSummary summary = summary(x, NOTHING);
		assertEquals(1, summary.chanceFrom(9) / 1.1285884e-19, 1e-4);
		assertEquals(1, summary.below(-9) / 1.1285884e-19, 1e-4);
		assertEquals(0, summary.below(Double.NEGATIVE_INFINITY), 0);
		assertEquals(1, summary.below(Double.POSITIVE_INFINITY), 0);
		assertTrue(Double.isNaN(summary.below(Double.NaN)));
	}

	@Test
	public void wholeNumbers() {
		for (int bins : new int[] { 3, 40 }) {
			network = new ProbabilisticNetwork("summary");
			ProbabilisticNode late = yesNo("Late", 0.25);
			ProbabilisticNode count = number("Count", NumericType.whole(0, 39), "case { Late = true -> uniform(10, 29); else -> uniform(0, 19) }",
					Collections.<Double>emptyList(), bins, late);
			NumericTables.compute(network);
			NumericSummary summary = summary(count, NOTHING);
			drawnAsBelow("one bar for each", summary, 0, 1, 40);
			drawnAsBelow("one bar for three", summary, 0, 3, 13);
			double sum = 0;
			double average = 0;
			for (int n = 0; n < 40; n++) {
				assertEquals("below " + n, sum, summary.below(n), 1e-6);
				assertEquals("below " + (n - 0.5), sum, summary.below(n - 0.5), 1e-6);
				assertEquals("from " + n, 1 - sum, summary.chanceFrom(n), 1e-6);
				double each = (n >= 10 && n < 30 ? 0.25 / 20 : 0) + (n < 20 ? 0.75 / 20 : 0);
				sum += each;
				average += n * each;
			}
			assertEquals(average, summary.average(), 1e-5);
			// up to 1: 0.075. Up to 25: 0.95; a little less than that needs 25 too
			assertArrayEquals(new double[] { 1, 25 }, values(summary.between(0.8999)), 0);
			assertNull(summary.getWideStep());
		}
	}

	@Test
	public void decisions() {
		ProbabilisticNode broken = yesNo("Broken", 0.2);
		DecisionNode on = add(new DecisionNode(), "On", YES_NO);
		ProbabilisticNode heat = real("Heat", "case { On = true and Broken = false -> normal(30, 4); else -> normal(20, 3) }", 5, on, broken);
		ProbabilisticNode warm = child("Warm", "case { Heat > 25 -> true; else -> false }", heat);
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), warm, on);
		set(value, 10, 0, 12, 1);
		NumericTables.compute(network);
		DoubleUnaryOperator switchedOn = x -> 0.8 * normal(x, 30, 4) + 0.2 * normal(x, 20, 3);
		DoubleUnaryOperator off = x -> normal(x, 20, 3);
		check("on", summary(heat, NOTHING, on, 0), 0, 60, switchedOn, 0.001, 1e-5, 15, 22, 25, 33);
		check("off", summary(heat, NOTHING, on, 1), 0, 60, off, 0.001, 1e-5, 15, 22, 25, 33);
		// the engine counts each option of an open decision the same
		check("open", summary(heat, NOTHING), 0, 60, x -> switchedOn.applyAsDouble(x) + off.applyAsDouble(x), 0.001, 1e-5, 15, 22, 25, 33);
		check("warm", summary(heat, NOTHING, on, 0, warm, 0), 0, 60, x -> x < 25 ? 0 : switchedOn.applyAsDouble(x), 0.001, 1e-5, 24, 26, 33);
	}

	/** While a decision is open, a number counts each option as much as it makes the findings probable, as the chance nodes do (#3488). */
	@Test
	public void aFindingThatDependsOnAnOpenDecision() {
		DecisionNode on = add(new DecisionNode(), "On", YES_NO);
		ProbabilisticNode heat = real("Heat", "case { On = true -> normal(30, 4); else -> normal(20, 3) }", 5, on);
		ProbabilisticNode alarm = add(new ProbabilisticNode(), "Alarm", YES_NO, on);
		for (double other : new double[] { .3, 0 }) { // 0: the option is impossible
			set(alarm, .9, .1, other, 1 - other);
			NumericTables.compute(network);
			NumericEvidence evidence = NumericEvidence.of(network, NOTHING);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
			algorithm.run();
			evidence.enter();
			((ProbabilisticNode) evidence.copyOf(alarm)).addFinding(0);
			algorithm.propagate();
			evidence.check(algorithm);
			NumericSummary summary = evidence.summary(heat);
			assertEquals((.9 * 30 + other * 20) / (.9 + other), summary.average(), 1e-3);
			double before = 0;
			BinEdges edges = heat.getNumericPart().getEdges();
			for (int i = 0; i < edges.getBinCount(); i++) {
				assertEquals(before, summary.below(edges.getEdge(i)), 1e-6);
				before += evidence.beliefs(heat)[i];
			}
			assertEquals(1, before, 1e-6);
		}
	}

	/** Evidence far out, in a wide bin, on a node that uses the value: the answer is off, and more bins there repair it. */
	@Test
	public void aWideStep() {
		ProbabilisticNode heat = real("Heat", "normal(80, 15)", 32);
		ProbabilisticNode reading = real("Reading", "normal(Heat, 2)", 32, heat);
		ProbabilisticNode light = child("Light", "case { Reading >= 128 -> true; else -> false }", reading);
		NumericTables.compute(network);
		assertNull(summary(heat, NOTHING).getWideStep());
		assertNull("it is known", summary(heat, value(heat, 130)).getWideStep());
		check("80", summary(heat, value(reading, 80)), 0, 160, x -> normal(x, 80, 15) * normal(80, x, 2), 0.5, 0.05, 79, 81);
		NumericSummary off = summary(heat, value(reading, 130));
		assertTrue("not near 125.9: " + off.between(0.9)[0].getValue(), off.between(0.9)[0].getValue() < 115);
		double[] wide = off.getWideStep();
		assertTrue(Arrays.toString(wide), wide[0] < 115 && wide[1] == Double.POSITIVE_INFINITY);
		assertTrue("evidence further down", summary(heat, NOTHING, light, 0).getWideStep() != null);

		List<Double> more = new ArrayList<Double>();
		for (double edge = 108; edge <= 142; edge++) {
			more.add(edge);
		}
		heat.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("normal(80, 15)", NumericType.REAL, types()), more,
				67));
		NumericTables.compute(network);
		NumericSummary fine = summary(heat, value(reading, 130));
		assertNull("after adding steps", fine.getWideStep());
		check("130", fine, 60, 200, x -> normal(x, 80, 15) * normal(130, x, 2), 0.35, 0.05, 125, 131);
		check("80 as before", summary(heat, value(reading, 80)), 0, 160, x -> normal(x, 80, 15) * normal(80, x, 2), 0.5, 0.05, 79, 81);
	}

	/** A comparison with a constant is exact in a wide bin too, so nothing is reported. */
	@Test
	public void aLimitNeedsNoMoreSteps() {
		ProbabilisticNode heat = real("Heat", "normal(80, 15)", 8);
		ProbabilisticNode alarm = child("Alarm", "case { Heat >= 120 -> true; else -> false }", heat);
		NumericTables.compute(network);
		NumericSummary summary = summary(heat, NOTHING, alarm, 0);
		assertNull(summary.getWideStep());
		check("alarm", summary, 0, 240, x -> x < 120 ? 0 : normal(x, 80, 15), 0.002, 1e-4, 121, 130);
	}

	private static double[] values(NumericSummary.End[] ends) {
		return new double[] { ends[0].getValue(), ends[1].getValue() };
	}

	/** Reading uses the values of two numbers, and only the second one has a wide bin. */
	@Test
	public void aWideStepOfTheSecondParent() {
		ProbabilisticNode load = real("Load", "normal(0, 1)", 8);
		ProbabilisticNode heat = real("Heat", "normal(80, 15)", 8);
		ProbabilisticNode reading = real("Reading", "normal(Load + Heat, 2)", 8, load, heat);
		NumericTables.compute(network);
		double[] wide = summary(heat, value(reading, 130)).getWideStep();
		assertTrue(Arrays.toString(wide), wide != null && wide[1] == Double.POSITIVE_INFINITY);
	}

	/** A bin of one whole number can't be made smaller. The other bin has nine, so the child does use the value. */
	@Test
	public void aSingleWholeNumberIsNeverWide() {
		ProbabilisticNode count = number("Count", NumericType.whole(0, 9), "uniform(0, 9)", Arrays.asList(9.0), 2);
		ProbabilisticNode loud = child("Loud", "bernoulli(logistic(20 * Count - 170))", count);
		NumericTables.compute(network);
		NumericSummary summary = summary(count, NOTHING, loud, 0);
		assertTrue(summary.chanceFrom(9) > 0.99);
		assertNull(summary.getWideStep());
		assertNotNull("the bin of nine numbers", summary(count, NOTHING, loud, 1).getWideStep());
	}

	@Test
	public void allCasesAreTheRange() {
		ProbabilisticNode x = number("X", NumericType.real(0, 10), "uniform(2, 8)", Collections.<Double>emptyList(), 4);
		NumericTables.compute(network);
		assertArrayEquals(new double[] { 0, 10 }, values(summary(x, NOTHING).between(1)), 0);
	}

	/** The Research lead's example: 95 in 100 cases are in one group, and 9 of 10 cases end just where hardly any value is. */
	@Test
	public void anEndBetweenTwoGroups() {
		ProbabilisticNode faulty = yesNo("Faulty", 0.05);
		ProbabilisticNode heat = real("Heat", "case { Faulty = true -> normal(130, 5); else -> normal(60, 5) }", 32, faulty);
		NumericTables.compute(network);
		NumericSummary summary = summary(heat, NOTHING);
		assertTrue("the average", summary.getPrecision().isExact());
		assertEquals(63.5, summary.average(), 1e-3);
		NumericSummary.End[] ends = summary.between(0.9);
		assertTrue(ends[0].isExact());
		assertFalse(ends[1].isFirm());
		assertFalse(ends[1].isExact());
		assertEquals(83.7, ends[1].getLowest(), 0.3);
		assertEquals(109.5, ends[1].getHighest(), 0.3);
		assertTrue(ends[1].getLowest() < ends[1].getValue() && ends[1].getValue() < ends[1].getHighest());

		set(faulty, 0.04, 0.96);
		NumericTables.compute(network);
		ends = summary(heat, NOTHING).between(0.9);
		assertTrue(ends[0].isExact() && ends[1].isExact());
		assertEquals(71.6, ends[1].getValue(), 0.05);
	}

	@Test
	public void anEndBetweenTwoWholeNumbers() {
		ProbabilisticNode rare = yesNo("Rare", 0.05);
		ProbabilisticNode count = number("Count", NumericType.whole(0, 9), "case { Rare = true -> uniform(4, 9); else -> uniform(0, 3) }",
				Collections.<Double>emptyList(), 10, rare);
		NumericTables.compute(network);
		NumericSummary.End[] ends = summary(count, NOTHING).between(0.9);
		assertTrue(ends[0].isExact());
		assertEquals(0, ends[0].getValue(), 0);
		assertFalse(ends[1].isExact());
		assertEquals(3, ends[1].getLowest(), 0);
		assertEquals(4, ends[1].getHighest(), 0);
	}

	/** The finding is only in the copy that the calculation uses, and the label sees it there. */
	@Test
	public void anObservedChildThatUsesTheValue() {
		ProbabilisticNode heat = real("Heat", "normal(60, 5)", 8);
		ProbabilisticNode smoke = child("Smoke", "bernoulli(logistic(Heat - 60))", heat);
		NumericTables.compute(network);
		assertTrue(summary(heat, NOTHING).getPrecision().isExact());
		NumericSummary summary = summary(heat, NOTHING, smoke, 0);
		assertSame(smoke, summary.getPrecision().getChild());
		assertSame(heat, summary.getPrecision().getParent());
		for (NumericSummary.End end : summary.between(0.9)) {
			assertTrue(end.isFirm());
			assertFalse(end.isExact());
		}
	}

	/** The propagation takes a soft finding out of the node. The label and the wide step still count it, also if nobody asked before. */
	@Test
	public void aSoftFindingAfterThePropagation() {
		ProbabilisticNode heat = real("Heat", "normal(60, 5)", 3);
		ProbabilisticNode smoke = child("Smoke", "bernoulli(logistic(Heat - 60))", heat);
		ProbabilisticNode alarm = add(new ProbabilisticNode(), "Alarm", YES_NO, smoke);
		set(alarm, 0.9, 0.1, 0.2, 0.8);
		NumericTables.compute(network);
		for (ProbabilisticNode node : new ProbabilisticNode[] { smoke, alarm }) {
			NumericEvidence evidence = NumericEvidence.of(network, NOTHING);
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
			algorithm.run();
			evidence.enter();
			((TreeVariable) evidence.copyOf(node)).addLikeliHood(new float[] { 0.99f, 0.01f });
			algorithm.propagate();
			assertFalse("it isn't in the node any more", ((TreeVariable) evidence.copyOf(node)).hasLikelihood());
			evidence.check(algorithm);
			algorithm.clearVirtualNodes();
			NumericSummary summary = evidence.summary(heat);
			assertSame(node.getName(), smoke, summary.getPrecision().getChild());
			assertNotNull(node.getName(), summary.getWideStep());
			assertFalse("a soft finding on Smoke doesn't say its state", evidence.precision(alarm).isExact());
		}
	}

	/** In farads, a capacitance is a tiny number. */
	@Test
	public void tinyAndLargeUnits() {
		for (double unit : new double[] { 1e-15, 1e-12, 1e-9, 1, 1e12 }) {
			network = new ProbabilisticNetwork("summary");
			ProbabilisticNode x = real("X", "normal(" + 10 * unit + ", " + unit + ")", 8);
			ProbabilisticNode zero = real("Zero", "normal(0, " + unit + ")", 3);
			NumericTables.compute(network);
			for (NumericSummary.End end : summary(x, NOTHING).between(0.9)) {
				assertEquals("unit " + unit, 1.6448536, Math.abs(end.getValue() / unit - 10), 1e-5);
				assertTrue(end.isExact());
			}
			assertEquals("unit " + unit, 0, summary(zero, NOTHING).between(0)[0].getValue() / unit, 1e-6);
		}
	}

	/** Hardly any value is from 10 to 20. A millionth more or less moves the end there by 0.3 % or 7 % of the distance. */
	@Test
	public void howFirmAnEndMustBe() {
		BinEdges edges = BinEdges.of(NumericType.real(0, 30), Collections.<Double>emptyList(), Arrays.asList(10.0, 20.0),
				Collections.<Double>emptyList());
		NumericDistribution[] rows = { new UniformDistribution(0, 30, false) };
		for (double between : new double[] { 4e-4, 2e-5 }) {
			NumericSummary summary = new NumericSummary(edges, rows, new double[] { 0.95 - between / 2, between, 0.05 - between / 2 },
					false, false, AnswerPrecision.EXACT);
			NumericSummary.End end = summary.between(0.9)[1];
			assertEquals(15, end.getValue(), 1e-6);
			assertEquals(2e-5 / between, end.getHighest() - end.getLowest(), 1e-6);
			assertEquals(between == 4e-4, end.isFirm());
		}
	}

	/** The distance is that of 9 of 10, also for the middle, whose two ends are the same. */
	@Test
	public void theMiddleIsFirm() {
		ProbabilisticNode x = real("X", "normal(3, 1)", 3);
		NumericTables.compute(network);
		NumericSummary.End middle = summary(x, NOTHING).between(0)[0];
		assertEquals(3, middle.getValue(), 1e-6);
		assertTrue(middle.isExact());
	}

	private static Map<ProbabilisticNode, NumericFinding> value(ProbabilisticNode node, double value) {
		return Collections.singletonMap(node, NumericFinding.value(value));
	}

	@Test
	public void theMiddleCanBeZero() {
		ProbabilisticNode x = real("X", "normal(0, 1)", 3);
		NumericTables.compute(network);
		assertArrayEquals(new double[2], values(summary(x, NOTHING).between(0)), 1e-6);
	}

	@Test
	public void anObservedValue() {
		ProbabilisticNode x = real("X", "normal(0, 1)", 4);
		NumericTables.compute(network);
		NumericSummary summary = summary(x, value(x, 0.3));
		assertEquals(0.3, summary.average(), 0);
		assertArrayEquals(new double[] { 0.3, 0.3 }, values(summary.between(0.9)), 0);
		assertTrue(summary.between(0.9)[0].isExact());
		assertEquals("less than 0.3", 0, summary.below(0.3), 0);
		assertEquals(1, summary.below(0.31), 0);
		assertEquals(1, summary.chanceFrom(0.3), 0);
	}

	/** Nothing is known inside a bin that was written by hand. */
	@Test
	public void writtenBins() {
		ProbabilisticNode isNew = yesNo("New", 0.4);
		ProbabilisticNode age = number("Age", NumericType.real(0, 20),
				"case { New = true -> uniform(0, 5); else -> bins { 0..5: 0.1, 5..10: 0.4, 10..20: 0.5 } }", Collections.<Double>emptyList(),
				4, isNew);
		NumericTables.compute(network);
		NumericSummary summary = summary(age, NOTHING);
		assertFalse(summary.isKnownInside());
		assertEquals(0.4 + 0.6 * 0.1, summary.below(5), 1e-6);
		assertEquals(0.3, summary.chanceFrom(10), 1e-6);
		assertTrue(Double.isNaN(summary.below(7)) && Double.isNaN(summary.chanceFrom(7)) && Double.isNaN(summary.average()));
		assertNull(summary.between(0.9));
		assertTrue("a chance at an edge has a label", summary.getPrecision().isExact());
		NumericSummary isKnown = summary(age, NOTHING, isNew, 0);
		assertTrue("the other row is out", isKnown.isKnownInside());
		assertEquals(2.5, isKnown.average(), 1e-6);
	}

	/** Less than 4.5 is less than 5, which is an edge. */
	@Test
	public void writtenBinsOfWholeNumbers() {
		ProbabilisticNode count = number("Count", NumericType.whole(0, 9), "bins { 0..5: 0.3, 5..9: 0.7 }", Collections.<Double>emptyList(),
				2);
		NumericTables.compute(network);
		NumericSummary summary = summary(count, NOTHING);
		assertEquals(0.3, summary.below(4.5), 1e-6);
		assertEquals(0.7, summary.chanceFrom(4.5), 1e-6);
		assertTrue(Double.isNaN(summary.below(4)));
	}

	/** More than half is too much, half isn't. */
	@Test
	public void howMuchIsTooMuch() {
		BinEdges edges = BinEdges.of(NumericType.real(0, 10), Collections.<Double>emptyList(), Arrays.asList(4.0),
				Collections.<Double>emptyList());
		NumericDistribution[] rows = { new UniformDistribution(0, 10, false) };
		assertArrayEquals(new double[] { 4, 10 }, new NumericSummary(edges, rows, new double[] { 0.49, 0.51 }, true, false, AnswerPrecision.EXACT).getWideStep(), 0);
		assertNull(new NumericSummary(edges, rows, new double[] { 0.5, 0.5 }, true, false, AnswerPrecision.EXACT).getWideStep());
		assertNull(new NumericSummary(edges, rows, new double[] { 0.49, 0.51 }, false, false, AnswerPrecision.EXACT).getWideStep());
	}

	/** The rows are the ones that filled the copy's tables, also if a table further up was changed without calculating again. */
	@Test
	public void aTableThatChangedAbove() {
		ProbabilisticNode faulty = yesNo("Faulty", 0.1);
		ProbabilisticNode heat = real("Heat", "case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", 3, faulty);
		ProbabilisticNode cost = real("Cost", "normal(10 * Heat, 20)", 6, heat);
		NumericTables.compute(network);
		set(faulty, 0.7, 0.3);
		NumericEvidence evidence = NumericEvidence.of(network, NOTHING);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		NumericSummary summary = evidence.summary(cost);
		// each row's distribution gives the row that is in the table
		NumericTables tables = NumericTables.forEvidence(evidence.getNetwork(), Collections.<Node, NumericFinding>emptyMap());
		NumericDistribution[] rows = tables.rowsOf(evidence.copyOf(cost));
		PotentialTable table = ((ProbabilisticNode) evidence.copyOf(cost)).getProbabilityFunction();
		BinEdges edges = tables.edgesOf(evidence.copyOf(cost));
		double average = 0;
		for (int row = 0; row < rows.length; row++) {
			for (int bin = 0; bin < edges.getBinCount(); bin++) {
				assertEquals(table.getValue(row * edges.getBinCount() + bin), rows[row].probability(edges.getEdge(bin), edges.getEdge(bin + 1)), 1e-6);
			}
			average += evidence.beliefs(heat)[row] * rows[row].mean();
		}
		assertEquals(average, summary.average(), 1e-2);
		assertEquals(10 * (0.7 * 85 + 0.3 * 60), summary.average(), 5);
	}

	@Test
	public void refusals() {
		ProbabilisticNode x = real("X", "normal(0, 1)", 4);
		ProbabilisticNode other = yesNo("Other", 0.5);
		NumericTables.compute(network);
		NumericEvidence evidence = NumericEvidence.of(network, NOTHING);
		for (ProbabilisticNode node : new ProbabilisticNode[] { x, other }) {
			try {
				evidence.summary(node);
				fail(node.getName());
			} catch (NumericModelException e) {
				assertTrue(e.getMessage(), e.getMessage().startsWith(node.getName() + ": "));
			}
		}
	}
}
