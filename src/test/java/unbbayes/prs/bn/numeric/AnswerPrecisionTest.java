package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/** Which answers are exact, and which are approximate (#2803, part 4). */
public class AnswerPrecisionTest {

	private static final List<String> YES_NO = Arrays.asList("true", "false");
	private static final List<Double> NONE = Collections.emptyList();
	private static final Map<ProbabilisticNode, NumericFinding> NOTHING = Collections.emptyMap();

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

	private void assertExact(Node query, Map<ProbabilisticNode, NumericFinding> findings) {
		AnswerPrecision precision = AnswerPrecision.of(network, query, findings);
		assertTrue(query.getName() + " " + precision, precision.isExact());
		assertNull(precision.getChild());
		assertNull(precision.getParent());
		assertEquals("exact", precision.toString());
	}

	private void assertApproximate(Node child, Node parent, Node query, Map<ProbabilisticNode, NumericFinding> findings) {
		AnswerPrecision precision = AnswerPrecision.of(network, query, findings);
		assertSame(precision.toString(), child, precision.getChild());
		assertSame(precision.toString(), parent, precision.getParent());
		assertEquals("approximate: " + child.getName() + " uses the value of " + parent.getName(), precision.toString());
	}

	private static Map<ProbabilisticNode, NumericFinding> observed(Object... nodesAndFindings) {
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		for (int i = 0; i < nodesAndFindings.length; i += 2) {
			findings.put((ProbabilisticNode) nodesAndFindings[i], (NumericFinding) nodesAndFindings[i + 1]);
		}
		return findings;
	}

	private ProbabilisticNode faulty;
	private ProbabilisticNode heat;
	private ProbabilisticNode alarm;
	private ProbabilisticNode smoke;

	/** An alarm reads the heat by a threshold; smoke uses its value. */
	private void motor() {
		faulty = written("Faulty", YES_NO, new float[] { 0.1f, 0.9f });
		heat = number("Heat", "case { Faulty = true -> normal(85, 10); else -> normal(60, 5) }", 6, faulty);
		alarm = child("Alarm", "case { Heat > 75 -> true; else -> false }", heat);
		smoke = child("Smoke", "bernoulli(logistic(0.2 * Heat - 16))", heat);
		NumericTables.compute(network);
	}

	@Test
	public void aThresholdAndAValue() {
		motor();
		assertExact(alarm, NOTHING);
		assertExact(heat, NOTHING);
		assertExact(faulty, NOTHING);
		assertApproximate(smoke, heat, smoke, NOTHING);
		alarm.addFinding(0);
		assertExact(faulty, NOTHING);
		assertExact(heat, NOTHING);
		assertExact(alarm, NOTHING);
		assertApproximate(smoke, heat, smoke, NOTHING);
	}

	/** Smoke can change the other answers only once it is observed itself, also if it is only thought to be likely. */
	@Test
	public void anObservedChildThatUsesTheValue() {
		motor();
		smoke.addFinding(0);
		for (Node query : new Node[] { faulty, heat, alarm }) {
			assertApproximate(smoke, heat, query, NOTHING);
		}
		assertExact(smoke, NOTHING);
		assertExact(faulty, observed(heat, NumericFinding.value(80)));
		assertExact(alarm, observed(heat, NumericFinding.value(80)));
		assertApproximate(smoke, heat, faulty, observed(heat, NumericFinding.range(80, 82)));
		smoke.resetEvidence();
		smoke.addLikeliHood(new float[] { 0.8f, 0.3f });
		assertApproximate(smoke, heat, faulty, NOTHING);
	}

	/** A soft finding on a node in the middle doesn't say its state, so what is above still counts for what is below. */
	@Test
	public void aSoftFindingInTheMiddle() {
		motor();
		ProbabilisticNode sprinkler = written("Sprinkler", YES_NO, new float[] { 0.9f, 0.1f, 0.2f, 0.8f }, smoke);
		smoke.addLikeliHood(new float[] { 0.8f, 0.3f });
		assertApproximate(smoke, heat, sprinkler, NOTHING);
		smoke.resetEvidence();
		smoke.addFinding(0);
		assertExact(sprinkler, NOTHING);
	}

	@Test
	public void valuesAndRanges() {
		motor();
		assertExact(smoke, observed(heat, NumericFinding.value(80)));
		assertExact(heat, observed(heat, NumericFinding.value(80)));
		assertApproximate(smoke, heat, smoke, observed(heat, NumericFinding.range(80, 82)));
		assertExact(alarm, observed(heat, NumericFinding.range(70, 80)));
		assertExact(faulty, observed(heat, NumericFinding.range(70, 80)));
	}

	/** That the heat is in some bin doesn't say its value. So the smoke still tells whether the motor is faulty. */
	@Test
	public void aBinIsNotAValue() {
		motor();
		heat.addFinding(3);
		assertExact(faulty, NOTHING);
		smoke.addFinding(0);
		assertApproximate(smoke, heat, faulty, NOTHING);
		assertExact(alarm, observed(heat, NumericFinding.value(80)));
	}

	/** Two causes of a number: an observation below makes them dependent, and then each one's own causes count too. */
	@Test
	public void whatIsNotConnected() {
		motor();
		ProbabilisticNode cough = written("Cough", YES_NO, new float[] { 0.9f, 0.1f, 0.2f, 0.8f }, smoke);
		ProbabilisticNode season = written("Season", Arrays.asList("dry", "wet"), new float[] { 0.5f, 0.5f });
		ProbabilisticNode cold = written("Cold", YES_NO, new float[] { 0.1f, 0.9f, 0.4f, 0.6f }, season);
		ProbabilisticNode sick = written("Sick", YES_NO, new float[] { 1, 0, 0.7f, 0.3f, 0.6f, 0.4f, 0, 1 }, cold, cough);
		assertExact(cold, NOTHING);
		assertApproximate(smoke, heat, cough, NOTHING);
		assertApproximate(smoke, heat, sick, NOTHING);
		sick.addFinding(0);
		assertApproximate(smoke, heat, season, NOTHING);
		assertApproximate(smoke, heat, faulty, NOTHING);
		cough.addFinding(0);
		assertExact(season, NOTHING);
		assertApproximate(smoke, heat, faulty, NOTHING);
	}

	@Test
	public void twoNumbersCompared() {
		ProbabilisticNode x = number("X", "normal(0, 1)", 8);
		x.setNumericPart(real("normal(0, 1)", Arrays.asList(0.5), 8));
		ProbabilisticNode y = number("Y", "normal(0, 2)", 8);
		ProbabilisticNode less = child("Less", "case { X < Y + 1 -> true; else -> false }", x, y);
		NumericTables.compute(network);
		assertApproximate(less, x, less, NOTHING);
		assertExact(less, observed(y, NumericFinding.value(-0.5)));
		assertApproximate(less, x, less, observed(y, NumericFinding.value(-0.51)));
		assertApproximate(less, y, less, observed(x, NumericFinding.value(0.5)));
		assertExact(less, observed(x, NumericFinding.value(0.5), y, NumericFinding.value(3)));
	}

	/** With one bin for each whole number, the bin says the value. */
	@Test
	public void wholeNumbers() {
		ProbabilisticNode die = whole("Die", "Int[1..6]", "uniform(1, 6)");
		ProbabilisticNode win = child("Win", "bernoulli(Die / 10)", die);
		NumericTables.compute(network);
		assertApproximate(win, die, win, NOTHING);
		NumericType type = die.getNumericPart().getType();
		die.setNumericPart(NumericPart.numeric(type, NumericParser.numeric("uniform(1, 6)", type, types()), NONE, 6));
		NumericTables.compute(network);
		assertEquals(6, die.getStatesSize());
		assertExact(win, NOTHING);
		win.addFinding(0);
		assertExact(die, NOTHING);
	}

	@Test
	public void aTableWrittenByHandReadsTheBin() {
		motor();
		ProbabilisticNode fan = add(new ProbabilisticNode(), "Fan", YES_NO, heat);
		float[] cells = new float[fan.getProbabilityFunction().tableSize()];
		Arrays.fill(cells, 0.5f);
		set(fan.getProbabilityFunction(), cells);
		assertExact(fan, NOTHING);
		assertExact(fan, observed(heat, NumericFinding.range(70, 80)));
	}

	/** A choice depends on every table above a utility or a finding, so one that uses a value makes it approximate. */
	@Test
	public void decisions() {
		motor();
		DecisionNode stop = add(new DecisionNode(), "Stop", YES_NO, alarm);
		UtilityNode cost = add(new UtilityNode(), "Cost", Collections.<String>emptyList(), stop, faulty);
		assertTrue(AnswerPrecision.ofUtilities(network, NOTHING).isExact());
		assertExact(faulty, NOTHING);
		smoke.addFinding(0);
		assertSame(smoke, AnswerPrecision.ofUtilities(network, NOTHING).getChild());
		assertTrue(AnswerPrecision.ofUtilities(network, observed(heat, NumericFinding.value(80))).isExact());
		smoke.resetEvidence();
		network.removeNode(cost);
		add(new UtilityNode(), "Damage", Collections.<String>emptyList(), stop, smoke);
		assertSame(smoke, AnswerPrecision.ofUtilities(network, NOTHING).getChild());
		assertApproximate(smoke, heat, faulty, NOTHING);
		stop.addFinding(0);
		assertExact(faulty, NOTHING);
	}

	/**
	 * What is exact doesn't change with the number of bins. Random networks, findings and queries: each one is calculated with 3
	 * and with 24 bins. Nine of ten answers called approximate do change, so the label isn't given too often.
	 */
	@Test
	public void exactAnswersDoNotDependOnTheNumberOfBins() throws Exception {
		int exact = 0;
		int approximate = 0;
		int changed = 0;
		for (int seed = 0; seed < 150; seed++) {
			double[][][] answers = new double[2][][];
			AnswerPrecision[][] labels = new AnswerPrecision[2][];
			for (int fine = 0; fine < 2; fine++) {
				// the first bits of neighbouring seeds are alike, and every network would get the same Y
				random(new Random(seed * 0x9E3779B97F4A7C15L), fine == 0 ? 3 : 24, answers, labels, fine);
			}
			for (int i = 0; i < answers[0].length; i++) {
				double difference = Math.abs(answers[0][i][0] - answers[1][i][0]);
				assertEquals("seed " + seed, labels[0][i].isExact(), labels[1][i].isExact());
				if (labels[0][i].isExact()) {
					exact++;
					assertEquals("seed " + seed + " query " + i, 0, difference, 1e-5);
				} else {
					approximate++;
					changed += difference > 1e-5 ? 1 : 0;
				}
			}
		}
		String counts = exact + " exact, " + approximate + " approximate, " + changed + " of them changed";
		assertTrue(counts, exact > 400 && approximate > 150 && changed > 0.9 * approximate);
	}

	/** Two nodes together: each alone can be exact while what one says about the other isn't, and what is known counts as for one. */
	@Test
	public void severalNodesTogether() {
		ProbabilisticNode a = written("A", YES_NO, new float[] { 0.3f, 0.7f });
		ProbabilisticNode x = number("X", "case { A = true -> normal(1, 1); else -> normal(-1, 2) }", 4, a);
		ProbabilisticNode b = written("B", YES_NO, new float[] { 0.6f, 0.4f });
		ProbabilisticNode c = child("C", "case { B = true -> bernoulli(logistic(X)); else -> bernoulli(0.5) }", x, b);
		NumericTables.compute(network);
		NumericEvidence evidence = NumericEvidence.of(network, NOTHING);
		assertTrue(evidence.precision(Arrays.asList(a, b)).isExact());
		assertTrue(evidence.precision(a).isExact());
		assertEquals("approximate: C uses the value of X", evidence.precision(Arrays.asList(a, c)).toString());
		// with C known, A and B have to do with each other through its table
		((TreeVariable) evidence.copyOf(c)).addFinding(0);
		assertEquals("approximate: C uses the value of X", evidence.precision(Arrays.asList(a, b)).toString());
		// a node that is known adds nothing, whatever its table reads
		assertTrue(evidence.precision(Collections.singletonList(c)).isExact());
		evidence = NumericEvidence.of(network, Collections.singletonMap(x, NumericFinding.value(0.5)));
		assertTrue(evidence.precision(Arrays.asList(a, b, c)).isExact());
	}

	/** Two discrete nodes, three numbers and three discrete children; some use values, and some only thresholds. */
	private void random(Random random, int bins, double[][][] answers, AnswerPrecision[][] labels, int at) {
		network = new ProbabilisticNetwork("random");
		ProbabilisticNode a = written("A", YES_NO, new float[] { 0.3f, 0.7f });
		ProbabilisticNode b = written("B", YES_NO, new float[] { 0.6f, 0.4f });
		ProbabilisticNode x = number("X", "case { A = true -> normal(1, 1); else -> normal(-1, 2) }", bins, a);
		ProbabilisticNode y = random.nextBoolean() ? number("Y", "case { X > 0.5 -> normal(2, 1); else -> normal(0, 1) }", bins, x)
				: number("Y", "normal(X, 1)", bins, x);
		ProbabilisticNode z = number("Z", "case { B = true -> normal(0, 1); else -> uniform(0, 4) }", bins, b);
		ProbabilisticNode[] children = new ProbabilisticNode[3];
		ProbabilisticNode[][] parents = { { x, z }, { y, z }, { x, y } };
		for (int i = 0; i < 3; i++) {
			String p = parents[i][0].getName();
			String q = parents[i][1].getName();
			String text = random.nextInt(3) > 0 ? "case { " + p + " > 1 and " + q + " <= 0.5 -> bernoulli(0.9); " + q
					+ " > 2 -> bernoulli(0.5); else -> bernoulli(0.1) }" : "bernoulli(logistic(" + p + " - 2 * " + q + "))";
			children[i] = child("C" + i, text, parents[i]);
		}
		NumericTables.compute(network);
		Map<ProbabilisticNode, NumericFinding> findings = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		for (ProbabilisticNode each : new ProbabilisticNode[] { x, y, z }) {
			int kind = random.nextInt(6);
			double value = random.nextInt(20) / 7.0;
			if (kind == 0) {
				findings.put(each, NumericFinding.value(value));
			} else if (kind == 1) {
				findings.put(each, NumericFinding.range(value - 1, value + 0.5));
			}
		}
		for (ProbabilisticNode each : children) {
			if (random.nextInt(3) == 0) {
				each.addFinding(random.nextInt(2));
			}
		}
		ProbabilisticNode[] queries = { a, b, children[0], children[1], children[2] };
		labels[at] = new AnswerPrecision[queries.length];
		for (int i = 0; i < queries.length; i++) {
			labels[at][i] = AnswerPrecision.of(network, queries[i], findings);
		}
		NumericEvidence evidence = NumericEvidence.of(network, findings);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(evidence.getNetwork());
		algorithm.run();
		evidence.enter();
		for (ProbabilisticNode each : children) {
			if (each.hasEvidence()) {
				((TreeVariable) evidence.copyOf(each)).addFinding(each.getEvidence());
			}
		}
		algorithm.propagate();
		JunctionTreeAlgorithm.checkEvidence(algorithm);
		answers[at] = new double[queries.length][];
		for (int i = 0; i < queries.length; i++) {
			answers[at][i] = evidence.beliefs(queries[i]);
		}
	}

	/** A table that another program computed from a number's value, with no formula in the node (#4203). */
	@Test
	public void aTableCanSayWhichNumbersItUsed() {
		ProbabilisticNode load = number("Load", "normal(0, 1)", 8);
		ProbabilisticNode alarm = written("Alarm", YES_NO, new float[] { .9f, .1f }, load);
		// an arc alone says nothing: the table has a column for each bin
		ProbabilisticNode[] two = { alarm };
		NumericTables.compute(network);
		assertExact(two[0], NOTHING);

		alarm.setValuesUsed("Load");
		assertApproximate(alarm, load, alarm, NOTHING);
		// nothing calculates the table again, so a value observed later leaves it as it was
		assertApproximate(alarm, load, alarm, observed(load, NumericFinding.value(1)));
		assertNull("it isn't a formula of the node", alarm.getNumericPart());
		assertEquals(Collections.singleton("Load"), ((ProbabilisticNode) alarm.clone(1)).getValuesUsed());

		alarm.setValuesUsed();
		assertTrue(alarm.getValuesUsed().isEmpty());
		assertExact(alarm, NOTHING);
	}
}
