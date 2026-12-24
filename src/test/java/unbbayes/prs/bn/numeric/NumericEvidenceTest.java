package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** Values and ranges observed of numbers (#2803, part 4), against closed forms. */
public class NumericEvidenceTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final List<Double> NONE = Collections.emptyList();

	private ProbabilisticNetwork network = new ProbabilisticNetwork("numeric");

	private <T extends Node> T add(T node, String name, List<String> states, Node... parents) {
		node.setName(name);
		states.forEach(node::appendState);
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		}
		network.addNode(node);
		for (Node parent : parents) {
			arc(parent, node);
		}
		return node;
	}

	private Edge arc(Node parent, Node child) {
		Edge edge = new Edge(parent, child);
		try {
			network.addEdge(edge);
		} catch (Exception e) {
			throw new AssertionError(e);
		}
		return edge;
	}

	private ProbabilisticNode written(String name, List<String> states, float[] values, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, states, parents);
		set(node.getProbabilityFunction(), values);
		return node;
	}

	private static void set(PotentialTable table, float... values) {
		assertEquals(values.length, table.tableSize());
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numeric = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (Node parent : parents) {
			if (parent instanceof ProbabilisticNode && ((ProbabilisticNode) parent).getNumericPart() != null
					&& ((ProbabilisticNode) parent).getNumericPart().isNumeric()) {
				numeric.put(parent.getName(), ((ProbabilisticNode) parent).getNumericPart().getType());
			} else {
				states.put(parent.getName(), NumericTables.states(parent));
			}
		}
		return ParentTypes.of(numeric, states);
	}

	private static NumericPart real(String text, Collection<Double> edges, int bins, Node... parents) {
		return NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, types(parents)), edges, bins);
	}

	private ProbabilisticNode number(String name, String text, int bins, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, Arrays.asList("not computed"), parents);
		node.setNumericPart(real(text, NONE, bins, parents));
		return node;
	}

	private ProbabilisticNode child(String name, String text, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, YES_NO, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(parents))));
		return node;
	}

	private ProbabilisticNode whole(String name, String type, String text, Node... parents) {
		ProbabilisticNode node = add(new ProbabilisticNode(), name, Arrays.asList("not computed"), parents);
		NumericType whole = NumericType.parse(type);
		node.setNumericPart(NumericPart.numeric(whole, NumericParser.numeric(text, whole, types(parents)), NONE, 3));
		return node;
	}

	private static final class Asked {
		final NumericEvidence evidence;
		final JunctionTreeAlgorithm algorithm;

		Asked(NumericEvidence evidence, JunctionTreeAlgorithm algorithm) {
			this.evidence = evidence;
			this.algorithm = algorithm;
		}

		double belief(Node node) {
			return evidence.beliefs(node)[0];
		}
	}

	private static Asked ask(ProbabilisticNetwork network, Map<ProbabilisticNode, NumericFinding> findings) {
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		algorithm.propagate();
		evidence.check(algorithm);
		return new Asked(evidence, algorithm);
	}

	/** Asks, and checks that nothing in the network itself has changed. */
	private Asked ask(ProbabilisticNode node, NumericFinding finding, Object... more) {
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		findings.put(node, finding);
		for (int i = 0; i < more.length; i += 2) {
			findings.put((ProbabilisticNode) more[i], (NumericFinding) more[i + 1]);
		}
		String before = content();
		Asked asked = ask(network, findings);
		assertEquals(before, content());
		return asked;
	}

	/** Asks with the findings that the network's nodes have, too. */
	private Asked askWithFindings(ProbabilisticNode number, NumericFinding finding) {
		NumericEvidence evidence = NumericEvidence.of(network, Collections.singletonMap(number, finding));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		for (Node each : network.getNodes()) {
			if (((TreeVariable) each).hasEvidence()) {
				((TreeVariable) evidence.copyOf(each)).addFinding(((TreeVariable) each).getEvidence());
			}
		}
		algorithm.propagate();
		evidence.check(algorithm);
		return new Asked(evidence, algorithm);
	}

	private String content() {
		StringBuilder text = new StringBuilder();
		for (Node each : network.getNodes()) {
			text.append(each.getName()).append(NumericTables.states(each)).append(each.getParents());
			if (each instanceof ProbabilisticNode) {
				text.append(Arrays.toString(((ProbabilisticNode) each).getProbabilityFunction().getValues()))
						.append(System.identityHashCode(((ProbabilisticNode) each).getNumericPart()))
						.append(((TreeVariable) each).hasEvidence());
			}
		}
		return text.toString();
	}

	private static BinEdges edges(ProbabilisticNode node) {
		return node.getNumericPart().getEdges();
	}

	private static String refused(Runnable action) {
		try {
			action.run();
		} catch (NumericModelException e) {
			return e.getMessage();
		}
		fail("not refused");
		return null;
	}

	private static double density(double x, double mean, double sd) {
		return Math.exp(-(x - mean) * (x - mean) / (2 * sd * sd)) / sd; // without a factor that all have
	}

	private static double between(double low, double high, double mean, double sd) {
		return new NormalDistribution(mean, sd).probability(low, high);
	}

	private static double posterior(double prior, double ifTrue, double ifFalse) {
		return prior * ifTrue / (prior * ifTrue + (1 - prior) * ifFalse);
	}

	private ProbabilisticNode faulty;
	private ProbabilisticNode heat;
	private ProbabilisticNode alarm;

	/** A faulty motor is hotter, and an alarm goes off above 75. */
	private void motor(int bins) {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		heat = number("Heat", "case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", bins, faulty);
		alarm = child("Alarm", "case { Heat > 75 -> true; else -> false }", heat);
		NumericTables.compute(network);
	}

	@Test
	public void aValue() {
		motor(4);
		for (double value : new double[] { 80, 70, 75, 74.99 }) {
			Asked asked = ask(heat, NumericFinding.value(value));
			assertEquals(posterior(0.1, density(value, 85, 10), density(value, 60, 5)), asked.belief(faulty), 1e-6);
			assertEquals("Heat > 75 at " + value, value > 75 ? 1 : 0, asked.belief(alarm), 0);
			double[] bins = asked.evidence.beliefs(heat);
			assertEquals(1, bins[edges(heat).binOf(value)], 0);
			assertEquals(1, Arrays.stream(bins).sum(), 0);
		}
	}

	/** A float can't hold these densities, but it can hold what they are compared with each other. */
	@Test
	public void aValueFarOutInATail() {
		motor(4);
		assertEquals(1, ask(heat, NumericFinding.value(300)).belief(faulty), 1e-6);
		ProbabilisticNode same = number("Same", "case { Faulty = true -> normal(0, 1); else -> normal(0.01, 1) }", 4, faulty);
		NumericTables.compute(network);
		// the two densities differ by a factor of e^(-0.5 (30^2 - 29.99^2)); both are about 1e-196
		double ratio = Math.exp(-0.5 * (30 * 30 - 29.99 * 29.99));
		assertEquals(posterior(0.1, ratio, 1), ask(same, NumericFinding.value(30)).belief(faulty), 1e-6);
	}

	/** One reading makes "true" impossible for a float, and the other one "false". Together they say nothing. */
	@Test
	public void twoReadingsThatDisagree() {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		String text = "case { Faulty = true -> normal(0, 1); else -> normal(100, 1) }";
		ProbabilisticNode a = number("A", text, 4, faulty);
		ProbabilisticNode b = number("B", text, 4, faulty);
		NumericTables.compute(network);
		Asked asked = ask(a, NumericFinding.value(0), b, NumericFinding.value(100));
		assertEquals(0.1, asked.belief(faulty), 1e-6);
		assertEquals("e^-5000 for both", -5000 - 2 * Math.log(Math.sqrt(2 * Math.PI)), asked.evidence.getLogScale(), 1e-6);
	}

	/**
	 * Two causes that are always the same, each with a reading, and the readings disagree. Each reading makes the other
	 * cause improbable by the same factor, down to e^-12500, which no double can hold. Together they say nothing.
	 */
	@Test
	public void readingsUnderDifferentParentsThatDisagree() {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		ProbabilisticNode copy = written("Copy", YES_NO, new float[] { 1, 0, 0, 1 }, faulty);
		ProbabilisticNode a = number("A", "normal(0, 1)", 4, faulty);
		ProbabilisticNode b = number("B", "normal(0, 1)", 4, copy);
		for (double far : new double[] { 5, 9, 11, 12, 13.5, 14, 15, 30, 50, 158 }) {
			a.setNumericPart(real("case { Faulty = true -> normal(0, 1); else -> normal(" + far + ", 1) }", NONE, 4, faulty));
			b.setNumericPart(real("case { Copy = true -> normal(0, 1); else -> normal(" + far + ", 1) }", NONE, 4, copy));
			NumericTables.compute(network);
			Asked asked = ask(a, NumericFinding.value(0), b, NumericFinding.value(far));
			assertEquals("at " + far, 0.1, asked.belief(faulty), 1e-6);
			assertEquals("at " + far, -far * far / 2, asked.evidence.getNetwork().getJunctionTree().getLogN(), 1e-3);
		}
	}

	/** A range so far out that a float has 0 for it, and one of its two rows even in double. */
	@Test
	public void aRangeFarOutInATail() {
		motor(4);
		assertEquals(1, ask(heat, NumericFinding.range(300, 301)).belief(faulty), 1e-6);
		ProbabilisticNode same = number("Same", "case { Faulty = true -> normal(0, 1); else -> normal(0.01, 1) }", 4, faulty);
		NumericTables.compute(network);
		double ratio = between(20, 21, 0, 1) / between(20, 21, 0.01, 1);
		assertEquals(posterior(0.1, ratio, 1), ask(same, NumericFinding.range(20, 21)).belief(faulty), 1e-6);
		assertEquals(posterior(0.1, ratio, 1),
				ask(same, NumericFinding.range(20, Double.POSITIVE_INFINITY)).belief(faulty), 1e-4);
	}

	/**
	 * Two readings that disagree, and the range or the threshold is so far out in a tail that no double can hold the
	 * probability of its bin (#3467).
	 */
	@Test
	public void aBinTooFarOutForADouble() {
		faulty = written("Faulty", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode r = number("R", "normal(0, 1)", 4, faulty);
		ProbabilisticNode s = number("S", "normal(0, 1)", 4, faulty);
		ProbabilisticNode below = child("Below", "case { R < 1 -> true; else -> false }", r);
		for (double far : new double[] { 20, 30, 40, 60, 100, 1000 }) {
			// true: e^(-far^2 / 2) for S = 0, times P(0 < R < 1); false: the tail beyond far - 1
			double z = far - 1;
			double inOne = 0.3413447460685429;
			double tail = (1 / z - Math.pow(z, -3) + 3 * Math.pow(z, -5)) / Math.sqrt(2 * Math.PI);
			double odds = Math.exp((z * z - far * far) / 2) * inOne / tail;
			double expected = odds / (1 + odds);
			r.setNumericPart(real("case { Faulty = true -> normal(0, 1); else -> normal(" + far + ", 1) }", NONE, 4, faulty));
			s.setNumericPart(real("case { Faulty = true -> normal(" + far + ", 1); else -> normal(0, 1) }", NONE, 4, faulty));
			NumericTables.compute(network);
			assertEquals("at " + far, expected, ask(r, NumericFinding.range(0, 1), s, NumericFinding.value(0)).belief(faulty),
					1e-4 * expected);
			below.addFinding(0);
			// 0.8413 instead of 0.3413 around 0, and nearly the same around far
			double more = expected * 0.8413447460685429 / inOne;
			assertEquals("below, at " + far, more, askWithFindings(s, NumericFinding.value(0)).belief(faulty), 1e-4 * more);
			below.resetEvidence();
			assertEquals("both ranges, at " + far, 0.5,
					ask(r, NumericFinding.range(0, 1), s, NumericFinding.range(0, 1)).belief(faulty), 1e-6);
		}
	}

	@Test
	public void aRangeTooFarOutForADouble() {
		faulty = written("Faulty", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode x = number("X", "case { Faulty = true -> normal(0, 1); else -> normal(1, 1) }", 4, faulty);
		NumericTables.compute(network);
		// far out, P(45 < X < 46) is density(45) / 45 nearly: the ratio is e^-44.5 * 44 / 45
		double expected = Math.exp(-44.5) * (1 / 45.0 - 1 / Math.pow(45, 3)) / (1 / 44.0 - 1 / Math.pow(44, 3));
		assertEquals(expected, ask(x, NumericFinding.range(45, 46)).belief(faulty), 1e-3 * expected);
		assertEquals(0, ask(x, NumericFinding.range(1e6, 1e7)).belief(faulty), 0);
	}

	/** Links whose probability no double can hold: a reading makes the unlikely side the one that counts. */
	@Test
	public void aLinkTooFarOutForADouble() {
		String[] texts = { "bernoulli(logistic(X))", "bernoulli(0.5 * logistic(X))", "bernoulli(exp(X - 1))",
				"bernoulli(min(logistic(X) + exp(X), 1))", "bernoulli(probit(X / 20))" };
		faulty = written("Faulty", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode x = number("X", "normal(0, 1)", 4, faulty);
		ProbabilisticNode y = child("Y", "bernoulli(0.5)", x);
		x.setNumericPart(real("case { Faulty = true -> uniform(-900, -899); else -> uniform(-901, -900) }", Arrays.asList(-900.0), 2, faulty));
		for (String text : texts) {
			y.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, YES_NO, types(x))));
			NumericTables.compute(network);
			y.addFinding(0);
			Asked asked = askWithFindings(x, NumericFinding.range(-901, -899));
			double up = text.contains("probit") ? 1 : Math.E; // the means of the two bins are 1 apart
			if (text.contains("probit")) {
				up = Math.exp(StandardNormal.logUpperTail(899.5 / 20) - StandardNormal.logUpperTail(900.5 / 20));
			}
			assertEquals(text, up / (1 + up), asked.belief(faulty), 1e-6);
			y.resetEvidence();
		}
		ProbabilisticNode level = add(new ProbabilisticNode(), "Level", Arrays.asList("low", "mid", "high"), x);
		level.setNumericPart(NumericPart.discrete(
				NumericParser.discrete("categorical(softmax([X, 0, 2 * X]))", Arrays.asList("low", "mid", "high"), types(x))));
		NumericTables.compute(network);
		level.addFinding(2);
		assertEquals(Math.E * Math.E / (1 + Math.E * Math.E), askWithFindings(x, NumericFinding.range(-901, -899)).belief(faulty), 1e-6);
		level.resetEvidence();
		ProbabilisticNode w = number("W", "bins { 0..1: logistic(X), 1..2: logistic(-X) }", 2, x);
		NumericTables.compute(network);
		assertEquals(Math.E / (1 + Math.E), ask(x, NumericFinding.range(-901, -899), w, NumericFinding.value(0.5)).belief(faulty), 1e-6);
	}

	/**
	 * With a decision, the engine has no second pass. What is possible, but too small for a float, is then too improbable, and not
	 * impossible.
	 */
	@Test
	public void tooImprobableWithADecision() {
		DecisionNode act = add(new DecisionNode(), "Act", YES_NO);
		faulty = written("Faulty", YES_NO, new float[] { 0.5f, 0.5f });
		add(new UtilityNode(), "Cost", Collections.<String>emptyList(), act, faulty);
		String text = "case { Faulty = true -> normal(0, 1); else -> normal(100, 1) }";
		ProbabilisticNode copy = written("Copy", YES_NO, new float[] { 1, 0, 0, 1 }, faulty);
		ProbabilisticNode a = number("A", text, 4, faulty);
		ProbabilisticNode b = number("B", text.replace("Faulty", "Copy"), 4, copy);
		NumericTables.compute(network);
		try {
			ask(a, NumericFinding.value(0), b, NumericFinding.value(100));
			fail("no answer in float");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	/**
	 * Findings that were made permanent are only in the compiled tables. The pass that starts from the nodes' tables would leave
	 * them out, so there is no answer then, and not a wrong one.
	 */
	@Test
	public void permanentFindingsAreNotLeftOut() throws Exception {
		faulty = written("Faulty", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode noise = written("Noise", YES_NO, new float[] { 0.9f, 0.1f, 0.2f, 0.8f }, faulty);
		ProbabilisticNode copy = written("Copy", YES_NO, new float[] { 1, 0, 0, 1 }, faulty);
		ProbabilisticNode a = number("A", "case { Faulty = true -> normal(0, 1); else -> normal(100, 1) }", 4, faulty);
		ProbabilisticNode b = number("B", "case { Copy = true -> normal(0, 1); else -> normal(100, 1) }", 4, copy);
		NumericTables.compute(network);
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		findings.put(a, NumericFinding.value(0));
		findings.put(b, NumericFinding.value(100));
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		algorithm.setAsPermanentEvidence(Collections.<INode, List<Float>>singletonMap(evidence.copyOf(noise), Arrays.asList(1f, 0f)), false);
		evidence.enter();
		algorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			assertEquals("right, with the permanent finding", 0.9 / 1.1, evidence.beliefs(faulty)[0], 1e-6);
			fail("the second pass can't know the permanent finding");
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
		}
	}

	/** The probability of the evidence, with the factor that the densities were divided by. */
	@Test
	public void theDensityOfTheEvidence() {
		motor(4);
		Asked asked = ask(heat, NumericFinding.value(80));
		double expected = (0.1 * density(80, 85, 10) + 0.9 * density(80, 60, 5)) / Math.sqrt(2 * Math.PI);
		assertEquals(Math.log(expected), Math.log(asked.evidence.getNetwork().PET()) + asked.evidence.getLogScale(), 1e-5);
	}

	@Test
	public void aRange() {
		motor(4);
		double[][] ranges = { { 80, 82 }, { 50, 90 }, { 70, 80 }, { Double.NEGATIVE_INFINITY, 62 }, { 100, Double.POSITIVE_INFINITY },
				{ Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }, { 75, 76 } };
		for (double[] range : ranges) {
			Asked asked = ask(heat, NumericFinding.range(range[0], range[1]));
			double hot = between(range[0], range[1], 85, 10);
			double cool = between(range[0], range[1], 60, 5);
			String name = Arrays.toString(range);
			assertEquals(name, posterior(0.1, hot, cool), asked.belief(faulty), 2e-6);
			double above = Math.max(75, range[0]);
			double rings = above >= range[1] ? 0 : 0.1 * between(above, range[1], 85, 10) + 0.9 * between(above, range[1], 60, 5);
			assertEquals(name, rings / (0.1 * hot + 0.9 * cool), asked.belief(alarm), 2e-6);
			double[] bins = asked.evidence.beliefs(heat);
			assertEquals("the node's own bins", heat.getStatesSize(), bins.length);
			for (int i = 0; i < bins.length; i++) {
				double low = Math.max(range[0], edges(heat).getEdge(i));
				double high = Math.min(range[1], edges(heat).getEdge(i + 1));
				double in = low >= high ? 0 : 0.1 * between(low, high, 85, 10) + 0.9 * between(low, high, 60, 5);
				assertEquals(name + " bin " + i, in / (0.1 * hot + 0.9 * cool), bins[i], 2e-6);
			}
		}
	}

	@Test
	public void twoRangesAndAValue() {
		motor(4);
		ProbabilisticNode noise = number("Noise", "case { Faulty = true -> normal(5, 2); else -> normal(3, 1) }", 5, faulty);
		ProbabilisticNode speed = number("Speed", "case { Faulty = true -> uniform(0, 10); else -> uniform(5, 9) }", 3, faulty);
		NumericTables.compute(network);
		Asked asked = ask(heat, NumericFinding.range(70, 80), noise, NumericFinding.range(3.5, 4), speed, NumericFinding.value(6));
		assertEquals(posterior(0.1, between(70, 80, 85, 10) * between(3.5, 4, 5, 2) / 10,
				between(70, 80, 60, 5) * between(3.5, 4, 3, 1) / 4), asked.belief(faulty), 1e-6);
	}

	/** A table that someone wrote says the same for all values in a bin, so both parts of a split bin get its column. */
	@Test
	public void aTableWrittenByHandBelow() {
		motor(3);
		ProbabilisticNode cause = written("Cause", YES_NO, new float[] { 0.5f, 0.5f });
		ProbabilisticNode smoke = add(new ProbabilisticNode(), "Smoke", YES_NO, cause, heat);
		int bins = heat.getStatesSize();
		float[] cells = new float[smoke.getProbabilityFunction().tableSize()];
		for (int i = 0; i < cells.length / 2; i++) {
			cells[2 * i] = (i + 1) / 20f;
			cells[2 * i + 1] = 1 - cells[2 * i];
		}
		set(smoke.getProbabilityFunction(), cells);
		ProbabilisticNode cough = number("Cough", "case { Smoke = true -> normal(5, 1); else -> normal(0, 1) }", 4, smoke);
		NumericTables.compute(network);

		int bin = edges(heat).binOf(80);
		double inBin = (cells[2 * (2 * bin)] + cells[2 * (2 * bin + 1)]) / 2;
		assertEquals(inBin, ask(heat, NumericFinding.value(80)).belief(smoke), 1e-6);
		double high = Math.min(81, edges(heat).getEdge(bin + 1));
		assertEquals(inBin, ask(heat, NumericFinding.range(80, high)).belief(smoke), 1e-6);

		// over two bins, and with a value observed below the table
		double[] weight = new double[bins];
		double sum = 0;
		double coughs = 0;
		for (int i = 0; i < bins; i++) {
			double low = Math.max(70, edges(heat).getEdge(i));
			double top = Math.min(82, edges(heat).getEdge(i + 1));
			weight[i] = low >= top ? 0 : 0.1 * between(low, top, 85, 10) + 0.9 * between(low, top, 60, 5);
			double smokes = (cells[2 * (2 * i)] + cells[2 * (2 * i + 1)]) / 2;
			coughs += weight[i] * smokes * density(3, 5, 1);
			sum += weight[i] * (smokes * density(3, 5, 1) + (1 - smokes) * density(3, 0, 1));
		}
		assertEquals(coughs / sum, ask(heat, NumericFinding.range(70, 82), cough, NumericFinding.value(3)).belief(smoke), 2e-6);
	}

	/** A number above and below: the value itself goes into the formula, and the parent's bins are weighed by the density. */
	@Test
	public void aValueBetweenNumbers() {
		ProbabilisticNode x = add(new ProbabilisticNode(), "X", Arrays.asList("not computed"));
		x.setNumericPart(real("normal(0, 1)", Arrays.asList(0.5), 32));
		ProbabilisticNode y = number("Y", "normal(X, 1)", 32, x);
		ProbabilisticNode z = child("Z", "bernoulli(logistic(2 * Y))", y);
		NumericTables.compute(network);
		Asked asked = ask(y, NumericFinding.value(1.25));
		assertEquals(1 / (1 + Math.exp(-2.5)), asked.belief(z), 1e-6);
		double[] bins = asked.evidence.beliefs(x);
		double below = 0;
		for (int i = 0; i < edges(x).binOf(0.5); i++) {
			below += bins[i];
		}
		// X given Y = 1.25 is normal with mean 0.625 and variance 0.5
		assertEquals(between(Double.NEGATIVE_INFINITY, 0.5, 0.625, Math.sqrt(0.5)), below, 1e-3);
	}

	@Test
	public void wholeNumbers() {
		ProbabilisticNode loaded = written("Loaded", YES_NO, new float[] { 0.25f, 0.75f });
		ProbabilisticNode die = whole("Die", "Int[1..6]", "case { Loaded = true -> uniform(4, 6); else -> uniform(1, 6) }", loaded);
		ProbabilisticNode six = child("Six", "case { Die = 6 -> true; else -> false }", die);
		NumericTables.compute(network);
		NumericDistribution rows = die.getNumericPart().getDistribution().numeric(die.getNumericPart().getType(), row("true"));
		Asked value = ask(die, NumericFinding.value(6));
		assertEquals(posterior(0.25, rows.density(6), 1 / 6.0), value.belief(loaded), 1e-6);
		assertEquals(1, value.belief(six), 0);
		Asked range = ask(die, NumericFinding.range(4.5, 6));
		double five = rows.density(5) + rows.density(6);
		assertEquals(posterior(0.25, five, 1 / 3.0), range.belief(loaded), 1e-6);
		assertEquals((0.25 * rows.density(6) + 0.75 / 6) / (0.25 * five + 0.75 / 3), range.belief(six), 1e-6);
		assertEquals("one whole number is a range too", value.belief(loaded), ask(die, NumericFinding.range(6, 6)).belief(loaded), 1e-6);
		assertEquals("Die: 2.5 is not a value of type Int[1..6].", refused(() -> ask(die, NumericFinding.value(2.5))));
		assertEquals("Die: the range 2.2..2.8 has no value of type Int[1..6].", refused(() -> ask(die, NumericFinding.range(2.2, 2.8))));
	}

	private static ParentValues row(String state) {
		return new ParentValues() {
			@Override
			public double number(ParentReference parent) {
				throw new AssertionError(parent);
			}

			@Override
			public String state(ParentReference parent) {
				return state;
			}
		};
	}

	/** In {@code bins { ... }} a value counts as its bin, but the child still compares the value itself. */
	@Test
	public void aValueInWrittenBins() {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		heat = number("Heat", "case { Faulty = true -> bins { 0..30: 0.2, 30..60: 0.3, 60..90: 0.5 };"
				+ " else -> bins { 0..30: 0.6, 30..60: 0.3, 60..90: 0.1 } }", 4, faulty);
		alarm = child("Alarm", "case { Heat <= 30 -> true; else -> false }", heat);
		NumericTables.compute(network);
		assertEquals(posterior(0.1, 0.2, 0.6), ask(heat, NumericFinding.value(12)).belief(faulty), 1e-6);
		assertEquals("on an edge, it belongs to the bin that starts there", 0.1, ask(heat, NumericFinding.value(30)).belief(faulty), 1e-6);
		assertEquals("30 <= 30", 1, ask(heat, NumericFinding.value(30)).belief(alarm), 0);
		assertEquals(0, ask(heat, NumericFinding.value(31)).belief(alarm), 0);
		assertEquals("the upper end of the last bin", posterior(0.1, 0.5, 0.1), ask(heat, NumericFinding.value(90)).belief(faulty), 1e-6);
		assertEquals(1, ask(heat, NumericFinding.value(90)).evidence.beliefs(heat)[edges(heat).binOf(89)], 0);
		assertEquals("a range of whole bins", posterior(0.1, 0.8, 0.4), ask(heat, NumericFinding.range(30, 90)).belief(faulty), 1e-6);
		assertEquals("Heat: the range 10..30 ends inside a bin, and nothing is known inside a bin of bins { ... }. Choose a range between"
				+ " its edges, -inf, 0, 30, 60, 90, inf, or add an edge to the distribution.",
				refused(() -> ask(heat, NumericFinding.range(10, 30))));
		try {
			ask(heat, NumericFinding.value(95));
			fail("95 is outside of all bins");
		} catch (ImpossibleEvidenceException e) {
			assertEquals("Heat can't be 95: its distribution never gives that.", e.getMessage());
			assertFalse(e.isTooImprobable());
		}
	}

	/** The probability of a bin and a density can't be compared, unless only one of them is above 0. */
	@Test
	public void aBinAndADensity() {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		heat = number("Heat", "case { Faulty = true -> bins { 0..30: 0.5, 30..60: 0.5 }; else -> uniform(30, 90) }", 4, faulty);
		NumericTables.compute(network);
		assertEquals("Heat: its value can't be observed, because bins { ... } doesn't say how probable a value inside a bin is, and another"
				+ " case of the distribution does. Observe a range between its edges, " + edges(heat) + ".",
				refused(() -> ask(heat, NumericFinding.value(42))));
		assertEquals(1, ask(heat, NumericFinding.value(12)).belief(faulty), 0);
		assertEquals(0, ask(heat, NumericFinding.value(70)).belief(faulty), 0);
	}

	@Test
	public void impossibleAndRefused() {
		ProbabilisticNode x = number("X", "uniform(0, 1)", 4);
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		ProbabilisticNode a = number("A", "case { Faulty = true -> uniform(0, 1); else -> uniform(5, 6) }", 4, faulty);
		ProbabilisticNode b = number("B", "case { Faulty = true -> uniform(0, 1); else -> uniform(5, 6) }", 4, faulty);
		NumericTables.compute(network);
		for (Runnable impossible : new Runnable[] { () -> ask(x, NumericFinding.value(2)),
				() -> ask(a, NumericFinding.value(0.5), b, NumericFinding.value(5.5)), () -> ask(x, NumericFinding.range(2, 3)) }) {
			try {
				impossible.run();
				fail("can't be true");
			} catch (ImpossibleEvidenceException e) {
				assertFalse(e.getMessage(), e.isTooImprobable());
			}
		}
		assertEquals("Faulty: it isn't a number, so it can't be 1.", refused(() -> ask(faulty, NumericFinding.value(1))));
		assertEquals("X: the range 0.5..0.5 is a single value: observe the value instead.",
				refused(() -> ask(x, NumericFinding.range(0.5, 0.5))));
		ProbabilisticNode percent = whole("Percent", "Real[0..100]", "uniform(0, 100)");
		NumericTables.compute(network);
		assertEquals("Percent: the range 100..200 is a single value: observe the value instead.",
				refused(() -> ask(percent, NumericFinding.range(100, 200))));
		assertEquals("A range goes from a number to one that isn't smaller, not from 2 to 1.", refused(() -> NumericFinding.range(2, 1)));
		assertEquals("inf isn't a value that can be observed.", refused(() -> NumericFinding.value(Double.POSITIVE_INFINITY)));
	}

	/** A split that makes a table too large is refused, and never answered with fewer bins. */
	@Test
	public void tooLarge() {
		motor(8);
		String before = System.getProperty(NumericTables.MAX_CELLS_PROPERTY);
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "16");
		try {
			String message = refused(() -> ask(heat, NumericFinding.range(80, 82)));
			assertTrue(message, message.startsWith("Heat: its table would have"));
		} finally {
			if (before == null) {
				System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
			} else {
				System.setProperty(NumericTables.MAX_CELLS_PROPERTY, before);
			}
		}
	}

	/** A value observed under a decision that is made keeps the expected utilities right (#3386). */
	@Test
	public void aDecisionAbove() {
		DecisionNode heater = add(new DecisionNode(), "Heater", Arrays.asList("on", "off"));
		ProbabilisticNode broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
		heat = number("Heat", "case { Heater = on and Broken = false -> normal(30, 2); else -> normal(20, 3) }", 6, heater, broken);
		UtilityNode cost = add(new UtilityNode(), "Cost", Collections.<String>emptyList(), broken);
		set(cost.getProbabilityFunction(), -50f, 0f);
		NumericTables.compute(network);
		String before = content();
		NumericEvidence evidence = NumericEvidence.of(network, Collections.singletonMap(heat, NumericFinding.value(26)));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		((TreeVariable) evidence.copyOf(heater)).addFinding(0);
		algorithm.propagate();
		double expected = posterior(0.2, density(26, 20, 3), density(26, 30, 2));
		assertEquals(expected, evidence.beliefs(broken)[0], 1e-6);
		assertEquals(-50 * expected, ((DecisionNode) evidence.copyOf(heater)).getMarginalAt(0), 1e-4);
		assertEquals(before, content());
		assertArrayEquals(new double[] { 1 }, new double[] { Arrays.stream(evidence.beliefs(heat)).sum() }, 0);
	}

	private DecisionNode on;
	private ProbabilisticNode broken;

	/** What the options of the decision are worth, or null if that is too improbable to compute. */
	private double[] utilities(Map<ProbabilisticNode, NumericFinding> findings, int decided) {
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		DecisionNode decision = (DecisionNode) evidence.copyOf(on);
		if (decided >= 0) {
			decision.addFinding(decided);
		}
		algorithm.propagate();
		try {
			evidence.check(algorithm);
		} catch (ImpossibleEvidenceException e) {
			assertTrue(e.getMessage(), e.isTooImprobable());
			return null;
		}
		return new double[] { decision.getMarginalAt(0), decision.getMarginalAt(1) };
	}

	private void heater() {
		on = add(new DecisionNode(), "On", YES_NO);
		broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
		heat = number("Heat", "case { On = true and Broken = false -> normal(60, 2); else -> normal(20, 2) }", 6, on, broken);
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken);
		set(value.getProbabilityFunction(), -50f, -10f);
	}

	/**
	 * An observed value can be possible under one option only, for a float. The other option's utility would read 0, and look like
	 * the best one. There is a message then, but not if the decision is made (#3467).
	 */
	@Test
	public void anOptionOfAnOpenDecisionThatIsLost() {
		heater();
		NumericTables.compute(network);
		for (double value : new double[] { 15, 20, 30, 35, 38 }) {
			double[] utilities = utilities(Collections.singletonMap(heat, NumericFinding.value(value)), -1);
			double sick = posterior(0.2, density(value, 20, 2), density(value, 60, 2));
			if (utilities != null) {
				assertEquals("on at " + value, -50 * sick - 10 * (1 - sick), utilities[0], 1e-4);
				assertEquals("off at " + value, -18, utilities[1], 1e-4);
			}
			assertEquals("an answer at " + value, value < 40, utilities != null);
		}
		for (double value : new double[] { 48, 50, 55, 60, 100 }) {
			Map<ProbabilisticNode, NumericFinding> findings = Collections.singletonMap(heat, NumericFinding.value(value));
			assertEquals("at " + value, null, utilities(findings, -1));
			assertEquals("switched on, at " + value, -10, utilities(findings, 0)[0], 1e-4);
		}
		assertEquals(null, utilities(Collections.singletonMap(heat, NumericFinding.range(58, 61)), -1));
	}

	/** A chain of 10 steps with a reading of each number, against the Kalman filter; readings far out are reported as a wide step. */
	@Test
	public void aChainWithReadings() {
		for (double slope : new double[] { 0.1, 1.5 }) {
			network = new ProbabilisticNetwork("chain");
			Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
			ProbabilisticNode last = null;
			double mean = 0;
			double variance = 0;
			for (int i = 0; i <= 10; i++) {
				last = i == 0 ? number("X0", "normal(0, 1)", 32) : number("X" + i, "normal(X" + (i - 1) + ", 1)", 32, last);
				findings.put(number("Y" + i, "normal(X" + i + ", 1)", 32, last), NumericFinding.value(slope * i));
				variance += 1;
				double gain = variance / (variance + 1);
				mean += gain * (slope * i - mean);
				variance *= 1 - gain;
			}
			NumericTables.compute(network);
			NumericSummary summary = ask(network, findings).evidence.summary(last);
			assertFalse(summary.getPrecision().isExact());
			if (slope < 1) {
				assertNull(summary.getWideStep());
				assertEquals(mean, summary.average(), 0.02);
				assertEquals(0.5, summary.below(mean), 0.01);
			} else {
				assertEquals("the outermost step", Double.POSITIVE_INFINITY, summary.getWideStep()[1], 0);
				assertTrue("far off", Math.abs(summary.average() - mean) > 1);
			}
		}
	}

	/** Two readings that disagree if it is switched on, whether it is broken or not. */
	@Test
	public void readingsThatDisagreeUnderOneOption() {
		on = add(new DecisionNode(), "On", YES_NO);
		broken = written("Broken", YES_NO, new float[] { 0.5f, 0.5f });
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken, on);
		set(value.getProbabilityFunction(), 90f, 0f, 90f, 0f);
		ProbabilisticNode a = number("A", "normal(0, 1)", 4, on, broken);
		ProbabilisticNode b = number("B", "normal(0, 1)", 4, on, broken);
		for (double far : new double[] { 3, 8, 14, 20, 100 }) {
			a.setNumericPart(real("case { On = true and Broken = false -> normal(" + far + ", 1); else -> normal(0, 1) }", NONE, 4, on, broken));
			b.setNumericPart(real("case { On = true and Broken = true -> normal(" + far + ", 1); else -> normal(0, 1) }", NONE, 4, on, broken));
			NumericTables.compute(network);
			Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
			findings.put(a, NumericFinding.value(0));
			findings.put(b, NumericFinding.value(0));
			double[] utilities = utilities(findings, -1);
			assertEquals("an answer at " + far, far < 9, utilities != null);
			if (utilities != null) {
				assertArrayEquals("at " + far, new double[] { 45, 45 }, utilities, 1e-4);
			}
		}
	}

	/** An option under which the value can't be is not a lost one. */
	@Test
	public void anImpossibleOptionIsNoReasonToRefuse() {
		on = add(new DecisionNode(), "On", YES_NO);
		broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
		heat = number("Heat", "case { On = true -> uniform(50, 70); Broken = true -> uniform(0, 30); else -> uniform(10, 30) }", 6, on,
				broken);
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken);
		set(value.getProbabilityFunction(), -50f, -10f);
		NumericTables.compute(network);
		double[] utilities = utilities(Collections.singletonMap(heat, NumericFinding.value(15)), -1);
		double sick = posterior(0.2, 1 / 30.0, 1 / 20.0);
		assertEquals(-50 * sick - 10 * (1 - sick), utilities[1], 1e-4);
	}

	/** What will be known when the decision is made counts too: an option can be lost for one outcome of it only. */
	@Test
	public void anOptionThatIsLostForOneOutcome() {
		ProbabilisticNode test = written("Test", YES_NO, new float[] { 0.5f, 0.5f });
		on = add(new DecisionNode(), "On", YES_NO, test);
		broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
		heat = number("Heat", "case { On = true and Test = true -> normal(60, 2); else -> normal(20, 2) }", 6, on, test);
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken, on);
		set(value.getProbabilityFunction(), -50f, -10f, -20f, -5f);
		NumericTables.compute(network);
		assertEquals(null, utilities(Collections.singletonMap(heat, NumericFinding.value(20)), -1));
		assertEquals(null, utilities(Collections.singletonMap(heat, NumericFinding.value(60)), -1));
		assertTrue(utilities(Collections.singletonMap(heat, NumericFinding.value(25)), 1) != null);
	}

	/** A state that another finding rules out doesn't count: the options are compared for the other states only. */
	@Test
	public void aRuledOutStateIsNoReasonToRefuse() {
		ProbabilisticNode test = written("Test", YES_NO, new float[] { 0.5f, 0.5f });
		on = add(new DecisionNode(), "On", YES_NO, test);
		broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
		heat = number("Heat", "case { On = true and Test = true -> normal(60, 2); else -> normal(20, 2) }", 6, on, test);
		UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken, on);
		set(value.getProbabilityFunction(), -50f, -10f, -20f, -5f);
		NumericTables.compute(network);
		for (boolean ruledOut : new boolean[] { false, true }) {
			NumericEvidence evidence = NumericEvidence.of(network, Collections.singletonMap(heat, NumericFinding.value(20)));
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
			algorithm.run();
			evidence.enter();
			if (ruledOut) {
				((ProbabilisticNode) evidence.copyOf(test)).addLikeliHood(new float[] { 0, 1 });
			}
			algorithm.propagate();
			try {
				evidence.check(algorithm);
				assertTrue("Test can be true", ruledOut);
			} catch (ImpossibleEvidenceException e) {
				assertTrue(e.getMessage(), e.isTooImprobable() && !ruledOut);
			}
		}
	}

	/**
	 * An outcome that is known before the decision and nearly impossible, whatever was observed, is no reason to refuse. That is
	 * different if only that outcome allows the findings: then the whole option is too improbable.
	 */
	@Test
	public void anOutcomeThatIsNearlyImpossibleByItself() {
		for (double limit : new double[] { 24, 30, 40, 60 }) {
			network = new ProbabilisticNetwork("n");
			ProbabilisticNode room = number("Room", "normal(20, 2)", 4);
			ProbabilisticNode hot = child("Hot", "case { Room > " + limit + " -> true; else -> false }", room);
			on = add(new DecisionNode(), "On", YES_NO, hot);
			broken = written("Broken", YES_NO, new float[] { 0.2f, 0.8f });
			heat = number("Heat", "case { Broken = true -> uniform(0, 30); else -> uniform(10, 30) }", 6, broken);
			ProbabilisticNode fire = number("Fire", "case { Hot = true -> uniform(0, 2); On = true -> uniform(3, 4); else -> uniform(0, 4) }",
					4, hot, on);
			UtilityNode value = add(new UtilityNode(), "Value", Collections.<String>emptyList(), broken, on);
			set(value.getProbabilityFunction(), -50f, -10f, -20f, -5f);
			NumericTables.compute(network);
			double[] utilities = utilities(Collections.singletonMap(heat, NumericFinding.value(5)), -1);
			assertTrue("an answer for " + limit, utilities != null);
			assertArrayEquals("for " + limit, new double[] { -50, -20 }, utilities, 1e-3);
			// switched on, Fire = 1 needs Hot = true
			utilities = utilities(Collections.singletonMap(fire, NumericFinding.value(1)), -1);
			assertEquals("Fire for " + limit, limit < 35, utilities != null);
		}
	}
}
