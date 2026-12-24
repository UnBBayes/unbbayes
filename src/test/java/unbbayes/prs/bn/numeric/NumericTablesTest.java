package unbbayes.prs.bn.numeric;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static unbbayes.prs.bn.numeric.NumericDistributionTest.refusal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges.Origin;

/** Bins and tables computed from distributions, against closed forms, and everything that is refused (#2803, part 2b). */
public class NumericTablesTest {

	private static final List<Double> NONE = Collections.emptyList();
	private static final NormalDistribution STANDARD = new NormalDistribution(0, 1);

	private final ProbabilisticNetwork network = new ProbabilisticNetwork("numeric");

	@After
	public void clearLimit() {
		System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
	}

	private ProbabilisticNode add(String name, List<String> states, Node... parents) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		states.forEach(node::appendState);
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		for (Node parent : parents) {
			try {
				network.addEdge(new Edge(parent, node));
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		}
		return node;
	}

	private ProbabilisticNode discrete(String name, float... prior) {
		ProbabilisticNode node = add(name, Arrays.asList("true", "false"));
		set(node, prior);
		return node;
	}

	private static void set(ProbabilisticNode node, float... values) {
		assertEquals(values.length, node.getProbabilityFunction().tableSize());
		for (int i = 0; i < values.length; i++) {
			node.getProbabilityFunction().setValue(i, values[i]);
		}
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numeric = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = ((ProbabilisticNode) parent).getNumericPart();
			if (part != null && part.isNumeric()) {
				numeric.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), Arrays.asList("true", "false"));
			}
		}
		return ParentTypes.of(numeric, states);
	}

	private ProbabilisticNode number(String name, NumericType type, String text, Collection<Double> user, int bins, Node... parents) {
		ProbabilisticNode node = add(name, Arrays.asList("not computed"), parents);
		node.setNumericPart(NumericPart.numeric(type, NumericParser.numeric(text, type, types(parents)), user, bins));
		return node;
	}

	private ProbabilisticNode child(String name, String text, Node... parents) {
		List<String> states = Arrays.asList("true", "false");
		ProbabilisticNode node = add(name, states, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, states, types(parents))));
		return node;
	}

	private static BinEdges edges(ProbabilisticNode node) {
		return node.getNumericPart().getEdges();
	}

	private static float[] table(ProbabilisticNode node) {
		PotentialTable table = node.getProbabilityFunction();
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	private JunctionTreeAlgorithm compile() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
		return algorithm;
	}

	/** H1 of #2603: P(X > t), and what the child says about the bins. With the threshold on an edge, few bins are enough. */
	@Test
	public void aThresholdIsExactWithAnyNumberOfBins() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 1);
		ProbabilisticNode y = child("Y", "case { X > 0.5 -> true; else -> false }", x);
		double above = STANDARD.probability(0.5, Double.POSITIVE_INFINITY);
		for (int bins : new int[] { 1, 4, 32 }) {
			x.setNumericPart(NumericPart.numeric(NumericType.REAL, x.getNumericPart().getDistribution(), NONE, bins));
			NumericTables.compute(network);
			assertEquals(Math.max(2, bins), x.getStatesSize());
			assertEquals(Arrays.asList(0.5), edges(x).getEdges(Origin.THRESHOLD));
			JunctionTreeAlgorithm algorithm = compile();
			assertEquals(bins + " bins", above, y.getMarginalAt(0), 1e-6);
			y.addFinding(0);
			algorithm.propagate();
			for (int i = 0; i < x.getStatesSize(); i++) {
				double low = Math.max(0.5, edges(x).getEdge(i));
				double high = edges(x).getEdge(i + 1);
				assertEquals("bin " + i + " of " + bins, high <= low ? 0 : STANDARD.probability(low, high) / above, x.getMarginalAt(i), 1e-6);
			}
			algorithm.reset();
			assertEquals("findings cleared, " + bins + " bins", above, y.getMarginalAt(0), 1e-6);
		}
	}

	/** Both sides of a threshold and both ways to write it, for real and for whole numbers. */
	@Test
	public void everyComparisonReadsTheRightSide() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 1);
		ProbabilisticNode n = number("N", NumericType.whole(1, 6), "uniform(1, 6)", NONE, 1);
		String[] conditions = { "X < 0.5", "X <= 0.5", "X > 0.5", "X >= 0.5", "0.5 < X", "0.5 >= X", "N < 3", "N <= 3", "N > 3", "N >= 3",
				"N = 3", "N != 3", "3 < N", "not N = 6 and X < 0.5" };
		double below = STANDARD.cumulative(0.5);
		double[] expected = { below, below, 1 - below, 1 - below, 1 - below, below, 2 / 6.0, 3 / 6.0, 3 / 6.0, 4 / 6.0, 1 / 6.0, 5 / 6.0,
				3 / 6.0, below * 5 / 6 };
		ProbabilisticNode[] children = new ProbabilisticNode[conditions.length];
		for (int i = 0; i < children.length; i++) {
			children[i] = child("Y" + i, "case { " + conditions[i] + " -> true; else -> false }", x, n);
		}
		NumericTables.compute(network);
		compile();
		for (int i = 0; i < children.length; i++) {
			assertEquals(conditions[i], expected[i], children[i].getMarginalAt(0), 1e-6);
		}
	}

	/** A discrete parent, a number and two children that compare it: each answer against its closed form. */
	@Test
	public void aNumberUnderADiscreteParent() {
		ProbabilisticNode d = discrete("D", 0.3f, 0.7f);
		ProbabilisticNode x = number("X", NumericType.REAL, "case { D = true -> normal(1, 1); else -> normal(0, 2) }", Arrays.asList(-1.0), 4, d);
		ProbabilisticNode y = child("Y", "case { X < 0.5 -> bernoulli(0.9); else -> bernoulli(0.2) }", x);
		ProbabilisticNode z = child("Z", "case { 2 <= X or D = true -> true; else -> false }", d, x);
		NumericTables.compute(network);
		assertEquals("-inf, -1, 0.5, 2, inf", edges(x).toString());
		assertEquals(Arrays.asList("-inf..-1", "-1..0.5", "0.5..2", "2..inf"), states(x));
		JunctionTreeAlgorithm algorithm = compile();
		double belowIfTrue = STANDARD.cumulative(-0.5);
		double belowIfFalse = STANDARD.cumulative(0.25);
		double yIfTrue = 0.2 + 0.7 * belowIfTrue;
		double yIfFalse = 0.2 + 0.7 * belowIfFalse;
		assertEquals(0.3 * yIfTrue + 0.7 * yIfFalse, y.getMarginalAt(0), 1e-6);
		assertEquals(0.3 + 0.7 * STANDARD.cumulative(-1), z.getMarginalAt(0), 1e-6);
		y.addFinding(0);
		algorithm.propagate();
		assertEquals(0.3 * yIfTrue / (0.3 * yIfTrue + 0.7 * yIfFalse), d.getMarginalAt(0), 1e-6);
	}

	/** Each cell is asked for by its coordinates, so a row can't land in another row's place. */
	@Test
	public void everyRowBelongsToItsParents() {
		ProbabilisticNode a = number("A", NumericType.REAL, "normal(0, 1)", NONE, 1);
		ProbabilisticNode d = discrete("D", 0.5f, 0.5f);
		ProbabilisticNode b = number("B", NumericType.whole(1, 6), "uniform(1, 6)", NONE, 1);
		ProbabilisticNode x = number("X", NumericType.REAL, "case { A < -1 -> normal(1, 1); A < 1 and D = true -> normal(2, 1);"
				+ " B = 6 -> normal(3, 1); B >= 3 -> normal(4, 1); else -> normal(5, 1) }", Arrays.asList(2.5, 3.5), 3, a, d, b);
		NumericTables.compute(network);
		assertEquals(3, a.getStatesSize());
		assertEquals(Arrays.asList("1..2", "3..5", "6"), states(b));
		PotentialTable table = x.getProbabilityFunction();
		assertEquals(3 * 3 * 2 * 3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] at = table.getMultidimensionalCoord(cell);
			int mean = at[1] == 0 ? 1 : at[1] == 1 && at[2] == 0 ? 2 : at[3] == 2 ? 3 : at[3] == 1 ? 4 : 5;
			double expected = new NormalDistribution(mean, 1).probability(edges(x).getEdge(at[0]), edges(x).getEdge(at[0] + 1));
			assertEquals(Arrays.toString(at), expected, table.getValue(cell), 1e-7);
		}
	}

	@Test
	public void automaticEdgesAreEquallyProbable() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(85, 10)", NONE, NumericPart.DEFAULT_BINS);
		NumericTables.compute(network);
		assertEquals(32, x.getStatesSize());
		for (float each : table(x)) {
			assertEquals(1 / 32.0, each, 1e-7);
		}
		assertEquals(31, edges(x).getEdges(Origin.AUTOMATIC).size());
	}

	/** Edges that must stay do so, and the automatic ones go where most of the probability still is. */
	@Test
	public void automaticEdgesFillUpAroundTheOthers() {
		NumericType range = NumericType.real(0, 100);
		ProbabilisticNode x = number("X", range, "uniform(0, 100)", Arrays.asList(90.0), 10);
		child("Y", "case { X < 40 -> true; else -> false }", x);
		NumericTables.compute(network);
		assertEquals(10, x.getStatesSize());
		assertEquals(Arrays.asList(40.0), edges(x).getEdges(Origin.THRESHOLD));
		assertEquals(Arrays.asList(90.0), edges(x).getEdges(Origin.USER));
		for (float each : table(x)) {
			assertEquals(0.1, each, 1e-7);
		}
	}

	@Test
	public void wholeNumbersGetNoMoreBinsThanValues() {
		ProbabilisticNode x = number("X", NumericType.whole(1, 6), "uniform(1, 6)", NONE, 32);
		NumericTables.compute(network);
		assertEquals(Arrays.asList("1", "2", "3", "4", "5", "6"), states(x));
		for (float each : table(x)) {
			assertEquals(1 / 6.0, each, 1e-7);
		}
	}

	@Test
	public void computingAgainGivesTheSame() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 8);
		ProbabilisticNode y = child("Y", "case { X > 0.5 -> bernoulli(0.7); else -> bernoulli(0.1) }", x);
		NumericTables.compute(network);
		BinEdges edges = edges(x);
		float[] ofX = table(x);
		float[] ofY = table(y);
		NumericTables.compute(network);
		assertEquals(edges, edges(x));
		assertArrayEquals(ofX, table(x), 0);
		assertArrayEquals(ofY, table(y), 0);
	}

	/** The states stay the same and the numbers don't: clearing the findings must not bring the old ones back. */
	@Test
	public void clearingTheFindingsGivesTheNewNumbers() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", Arrays.asList(0.0), 2);
		NumericTables.compute(network);
		compile();
		x.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("normal(1, 1)", NumericType.REAL, types()),
				Arrays.asList(0.0), 2));
		NumericTables.compute(network);
		compile().reset();
		assertEquals(STANDARD.cumulative(-1), x.getMarginalAt(0), 1e-6);
	}

	@Test
	public void aNetworkWithoutDistributionsIsNotTouched() {
		ProbabilisticNode d = discrete("D", 0.3f, 0.7f);
		ProbabilisticNode e = add("E", Arrays.asList("a", "b"), d);
		set(e, 0.1f, 0.9f, 0.4f, 0.6f);
		compile();
		e.addFinding(1);
		float[] values = e.getProbabilityFunction().getValues();
		NumericTables.compute(network);
		assertSame(values, e.getProbabilityFunction().getValues());
		assertArrayEquals(new float[] { 0.1f, 0.9f, 0.4f, 0.6f }, table(e), 0);
		assertEquals(1, e.getEvidence());
	}

	@Test
	public void aFindingGoesOnlyWhenItsBinsChange() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 4);
		NumericTables.compute(network);
		compile();
		x.addFinding(3);
		NumericTables.compute(network);
		assertEquals(3, x.getEvidence());
		x.setNumericPart(NumericPart.numeric(NumericType.REAL, x.getNumericPart().getDistribution(), NONE, 2));
		NumericTables.compute(network);
		assertFalse(x.hasEvidence());
	}

	/** Probabilities given per bin: their edges are the bins, and a child may compare only with them. */
	@Test
	public void writtenBins() {
		NumericType range = NumericType.real(0, 200);
		ProbabilisticNode x = number("X", range, "bins { 0..90: 0.25, 90..200: 0.75 }", NONE, 32);
		ProbabilisticNode y = child("Y", "case { X >= 90 -> true; else -> false }", x);
		NumericTables.compute(network);
		assertArrayEquals(new float[] { 0.25f, 0.75f }, table(x), 0);
		compile();
		assertEquals(0.75, y.getMarginalAt(0), 1e-7);
		child("Z", "case { X < 50 -> true; else -> false }", x);
		assertEquals("X: Z needs an edge at 50, but nothing is known inside a bin of bins { ... }. The edges there are 0, 90, 200.",
				refused());
	}

	/** The last written bin has the largest number too, so its last edge is one above it. */
	@Test
	public void writtenBinsOfWholeNumbers() {
		ProbabilisticNode x = number("X", NumericType.whole(0, 20), "bins { 0..4: 0.25, 4..10: 0.75 }", NONE, 32);
		ProbabilisticNode y = child("Y", "case { X <= 3 -> true; else -> false }", x);
		ProbabilisticNode z = child("Z", "case { X <= 10 -> true; else -> false }", x);
		NumericTables.compute(network);
		assertEquals(Arrays.asList("0..3", "4..10", "11..20"), states(x));
		assertArrayEquals(new float[] { 0.25f, 0.75f, 0 }, table(x), 0);
		compile();
		assertEquals(0.25, y.getMarginalAt(0), 1e-7);
		assertEquals(1, z.getMarginalAt(0), 1e-7);
	}

	/** One arm knows only its bins, the other one knows everything: the bins are those of the first, and no edge is added. */
	@Test
	public void writtenBinsBesideAnotherDistribution() {
		ProbabilisticNode d = discrete("D", 0.5f, 0.5f);
		ProbabilisticNode x = number("X", NumericType.real(0, 200),
				"case { D = true -> bins { 0..90: 0.25, 90..200: 0.75 }; else -> uniform(0, 200) }", NONE, 32, d);
		NumericTables.compute(network);
		assertArrayEquals(new float[] { 0.25f, 0.75f, 0.45f, 0.55f }, table(x), 1e-7f);
	}

	/** @return the message, after checking that no node changed */
	private String refused() {
		List<List<String>> states = new ArrayList<List<String>>();
		List<float[]> tables = new ArrayList<float[]>();
		List<NumericPart> parts = new ArrayList<NumericPart>();
		for (Node node : network.getNodes()) {
			states.add(states(node));
			tables.add(table((ProbabilisticNode) node));
			parts.add(((ProbabilisticNode) node).getNumericPart());
		}
		String message = refusal(() -> NumericTables.compute(network));
		for (int i = 0; i < states.size(); i++) {
			ProbabilisticNode node = (ProbabilisticNode) network.getNodes().get(i);
			assertEquals(states.get(i), states(node));
			assertArrayEquals(tables.get(i), table(node), 0);
			assertSame(parts.get(i), node.getNumericPart());
		}
		return message;
	}

	/** The first node could be computed, the last one not: the first one must stay as it was too. */
	@Test
	public void whatIsNotThereYetIsRefused() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 4);
		ProbabilisticNode w = number("W", NumericType.REAL, "normal(2 * X, 1)", Arrays.asList(0.0), 2, x);
		assertEquals("W: it uses the value of X. For now, a numeric parent can only be compared with a constant (#2803).", refused());
		w.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("2 * X", NumericType.REAL, types(x)), NONE, 2));
		assertTrue(refused().startsWith("W: The value 2 * X is fixed by the parents"));
		w.setNumericPart(NumericPart.numeric(NumericType.REAL,
				NumericParser.numeric("case { X < 0 -> normal(0, 1); else -> normal(1, 1) }", NumericType.REAL, types(x)), NONE, 3));
		assertEquals("W: it has parents, so its bins can't be chosen automatically yet (#2803). Give it edges for 3 bins, or ask for fewer.",
				refused());
	}

	@Test
	public void aLinkAndTwoComparedNumbersAreRefused() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 4);
		ProbabilisticNode w = number("W", NumericType.REAL, "normal(0, 1)", NONE, 4);
		ProbabilisticNode y = child("Y", "bernoulli(logistic(X))", x, w);
		assertTrue(refused().startsWith("Y: it uses the value of X."));
		y.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { W < X -> true; else -> false }",
				Arrays.asList("true", "false"), types(x, w))));
		assertTrue(refused().startsWith("Y: it uses the value of "));
	}

	@Test
	public void aTableOverTheLimitIsRefusedWithItsSize() {
		ProbabilisticNode a = number("A", NumericType.REAL, "normal(0, 1)", NONE, 32);
		ProbabilisticNode b = number("B", NumericType.REAL, "normal(0, 1)", NONE, 32);
		ProbabilisticNode y = child("Y", "case { A < 0 and B < 0 -> true; else -> false }", a, b);
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "2047");
		assertEquals("Y: its table would have 2,048 cells: 2 (Y) x 32 (A) x 32 (B). The limit for one table is 2,047. Use fewer bins"
				+ " or fewer parents, or raise the limit with the system property unbbayes.numeric.maxTableCells.", refused());
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "2048");
		NumericTables.compute(network);
		assertEquals(2048, y.getProbabilityFunction().tableSize());
	}

	@Test
	public void theLimitIsFourMillionUnlessSetToANumberAboveZero() {
		assertEquals(4194304, NumericTables.getMaxCells());
		for (String wrong : new String[] { "0", "-5", "many" }) {
			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, wrong);
			assertEquals(wrong, 4194304, NumericTables.getMaxCells());
		}
	}

	/** Far more cells than an int or a long can count. */
	@Test
	public void aHugeTableIsRefusedWithoutBuildingIt() {
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "100");
		Node[] parents = new Node[20];
		// the arcs are made while each parent has one state, so the table is still small
		for (int i = 0; i < parents.length; i++) {
			parents[i] = number("P" + i, NumericType.REAL, "normal(0, 1)", NONE, 32);
		}
		child("Y", "bernoulli(0.5)", parents);
		assertTrue(refused().startsWith("Y: its table would have 2,535,301,200,456,4"));
	}

	/** A table that someone wrote has a column for each bin. */
	@Test
	public void aHandWrittenChildKeepsTheBins() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", Arrays.asList(0.0), 2);
		NumericTables.compute(network);
		ProbabilisticNode hand = add("Hand", Arrays.asList("a", "b"), x);
		set(hand, 0.1f, 0.9f, 0.6f, 0.4f);
		NumericTables.compute(network); // the same bins
		assertArrayEquals(new float[] { 0.1f, 0.9f, 0.6f, 0.4f }, table(hand), 0);
		child("Y", "case { X < 1 -> true; else -> false }", x);
		assertEquals("X: its bins can't change, because the table of Hand was written for the edges -inf, 0, inf."
				+ " The new edges would be -inf, 0, 1, inf.", refused());
	}

	@Test
	public void whatDoesNotFitTheNetworkIsRefused() {
		ProbabilisticNode x = number("X", NumericType.REAL, "normal(0, 1)", NONE, 2);
		ProbabilisticNode other = number("Other", NumericType.REAL, "normal(0, 1)", NONE, 2);
		ProbabilisticNode d = discrete("D", 0.5f, 0.5f);
		ProbabilisticNode y = child("Y", "bernoulli(0.5)", x, d);
		y.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { Other < 0 -> true; else -> false }",
				Arrays.asList("true", "false"), types(other))));
		assertEquals("Y: Other isn't one of its parents.", refused());
		y.setNumericPart(NumericPart.discrete(NumericParser.discrete("case { D = maybe -> true; else -> false }",
				Arrays.asList("true", "false"), ParentTypes.of(Collections.<String, NumericType>emptyMap(),
						Collections.singletonMap("D", Arrays.asList("maybe"))))));
		assertEquals("Y: D has no state maybe.", refused());
		y.setNumericPart(null);
		network.removeNode(y);
		NumericTables.compute(network);
		x.appendState("extra");
		assertEquals("X: it has 3 states, but 2 bins. A numeric node's states can't be edited.", refused());
	}

	/** The message says for which values of the parents. */
	@Test
	public void aDistributionThatLeavesItsRangeIsRefused() {
		ProbabilisticNode d = discrete("D", 0.5f, 0.5f);
		number("X", NumericType.real(0, 10), "case { D = true -> uniform(0, 10); else -> normal(5, 1) }", Arrays.asList(5.0), 2, d);
		String message = refused();
		assertTrue(message, message.startsWith("X: ") && message.endsWith(" This is for D = false."));
	}

	/** From the review of part 2a. */
	@Test
	public void aNumericPartRefusesWhatDoesNotFitIt() {
		NumericType range = NumericType.real(0, 200);
		NodeDistribution number = NumericParser.numeric("uniform(0, 200)", range, types());
		NodeDistribution coin = NumericParser.discrete("bernoulli(0.5)", Arrays.asList("true", "false"), types());
		assertEquals(coin + " is for a node with states, not for a number.",
				refusal(() -> NumericPart.numeric(range, coin, NONE, 2)));
		assertEquals(number + " is for a numeric node, not for one with states.", refusal(() -> NumericPart.discrete(number)));
		NumericPart part = NumericPart.numeric(range, number, Arrays.asList(90.0), 2);
		assertEquals("The bins must keep the edge 90, which the user asked for. Their edges are 0, 50, 200.",
				refusal(() -> part.withEdges(BinEdges.of(range, NONE, Arrays.asList(50.0), NONE))));
		assertNull(part.getEdges());
	}
}
