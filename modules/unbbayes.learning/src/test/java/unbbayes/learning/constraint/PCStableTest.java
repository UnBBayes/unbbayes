package unbbayes.learning.constraint;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.constraint.ContingencyTest.Statistic;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * PC-stable (#378): Meek's rules and the DAG extension on small graphs, exact recovery with a
 * d-separation oracle, and recovery from data sampled from Asia and Alarm.
 */
public class PCStableTest {

	/**
	 * Asia's true CPDAG: the v-structures T -&gt; E &lt;- L and E -&gt; D &lt;- B, E -&gt; X by
	 * R1, and the three edges at the roots left undirected.
	 */
	private static final List<String> ASIA_CPDAG = sorted("A -- T", "B -- S", "L -- S", "B -> D",
			"E -> D", "E -> X", "L -> E", "T -> E");

	/**
	 * Enough rows for Asia: A -&gt; T -&gt; E is weak (A and T are rare), and below about 100,000
	 * rows A and E often test marginally independent, which turns A - T - E into a false
	 * v-structure.
	 */
	private static final int ASIA_ROWS = 100000;
	private static final int ALARM_ROWS = 10000;
	private static final long SEED = 378L;

	private static SampledNetwork asia;
	private static SampledNetwork alarm;
	private static int[][] alarmData;

	@BeforeClass
	public static void loadNetworks() throws Exception {
		asia = SampledNetwork.load("asia.net");
		alarm = SampledNetwork.load("alarm.net");
		alarmData = alarm.sample(ALARM_ROWS, SEED);
	}

	private static List<String> sorted(String... edges) {
		List<String> list = new ArrayList<String>(Arrays.asList(edges));
		Collections.sort(list);
		return list;
	}

	// ------------------------------------------------------------------ Meek's rules

	@Test
	public void meekRuleR1OrientsAwayFromACollider() {
		Pdag g = new Pdag(Arrays.asList("a", "b", "c"));
		g.addDirected("a", "b");
		g.addUndirected("b", "c");
		PCStable.applyMeekRules(g);
		assertTrue(g.isDirected("b", "c"));
	}

	@Test
	public void meekRuleR2AvoidsACycle() {
		Pdag g = new Pdag(Arrays.asList("a", "b", "c"));
		g.addDirected("a", "c");
		g.addDirected("c", "b");
		g.addUndirected("a", "b");
		PCStable.applyMeekRules(g);
		assertTrue(g.isDirected("a", "b"));
	}

	@Test
	public void meekRuleR3() {
		// a - c -> b, a - d -> b, a - b, c and d not adjacent
		Pdag g = new Pdag(Arrays.asList("a", "b", "c", "d"));
		g.addUndirected("a", "c");
		g.addUndirected("a", "d");
		g.addUndirected("a", "b");
		g.addDirected("c", "b");
		g.addDirected("d", "b");
		PCStable.applyMeekRules(g);
		assertTrue(g.isDirected("a", "b"));
		assertTrue(g.isUndirected("a", "c"));
		assertTrue(g.isUndirected("a", "d"));
	}

	@Test
	public void meekRulesLeaveAnUndirectedChainAlone() {
		Pdag g = new Pdag(Arrays.asList("a", "b", "c"));
		g.addUndirected("a", "b");
		g.addUndirected("b", "c");
		PCStable.applyMeekRules(g);
		assertEquals(sorted("a -- b", "b -- c"), g.getEdges());
	}

	// ------------------------------------------------------------------ DAG extension

	@Test
	public void dagExtensionKeepsSkeletonAndVStructures() throws Exception {
		Pdag cpdag = new PCStable(asia.oracle(), asia.names).learn();
		Pdag.DagExtension extension = cpdag.toDag();
		assertTrue(extension.getWarnings().toString(), extension.isConsistent());
		Pdag dag = extension.getDag();
		assertTrue(dag.isFullyDirected());
		assertEquals(skeleton(cpdag), skeleton(dag));
		assertEquals(vStructures(asia.trueDag()), vStructures(dag));
		assertTrue(isAcyclic(dag));
		// every arc of the CPDAG is kept
		for (String edge : cpdag.getEdges()) {
			if (edge.contains("->")) {
				assertTrue(edge, dag.getEdges().contains(edge));
			}
		}
	}

	@Test
	public void dagExtensionOfAnUndirectedChainAddsNoVStructure() {
		Pdag g = new Pdag(Arrays.asList("a", "b", "c", "d"));
		g.addUndirected("a", "b");
		g.addUndirected("b", "c");
		g.addUndirected("c", "d");
		Pdag dag = g.toDag().getDag();
		assertTrue(vStructures(dag).isEmpty());
		assertEquals(3, dag.getEdgeCount());
	}

	@Test
	public void dagExtensionFallsBackWhenNoConsistentExtensionExists() {
		// a 4-cycle of undirected edges has no extension without a new v-structure
		Pdag g = new Pdag(Arrays.asList("a", "b", "c", "d"));
		g.addUndirected("a", "b");
		g.addUndirected("b", "c");
		g.addUndirected("c", "d");
		g.addUndirected("d", "a");
		Pdag.DagExtension extension = g.toDag();
		assertFalse(extension.isConsistent());
		assertTrue(extension.getDag().isFullyDirected());
		assertTrue(isAcyclic(extension.getDag()));
		assertEquals(4, extension.getDag().getEdgeCount());
	}

	// ------------------------------------------------------------------ oracle

	@Test
	public void oracleRecoversAsiasCpdag() {
		PCStable pc = new PCStable(asia.oracle(), asia.names);
		Pdag cpdag = pc.learn();
		assertEquals(ASIA_CPDAG, cpdag.getEdges());
		assertTrue(pc.getConflicts().isEmpty());
		assertTrue(pc.getSepset("T", "L").isEmpty());
		assertTrue(pc.getSepset("A", "E").contains("T"));
		assertNull(pc.getSepset("T", "E"));
	}

	@Test
	public void oracleRecoversAlarmsEquivalenceClass() {
		Pdag truth = alarm.trueDag();
		Pdag cpdag = new PCStable(alarm.oracle(), alarm.names).learn();
		assertEquals(skeleton(truth), skeleton(cpdag));
		assertEquals(vStructures(truth), vStructures(cpdag));
		// each arc in the CPDAG is an arc of the true DAG
		for (String edge : cpdag.getEdges()) {
			if (edge.contains("->")) {
				assertTrue(edge, truth.getEdges().contains(edge));
			}
		}
		// and Meek's rules are complete: re-running them changes nothing
		Pdag again = new Pdag(cpdag);
		PCStable.applyMeekRules(again);
		assertEquals(cpdag.getEdges(), again.getEdges());
	}

	@Test
	public void maxConditioningSizeStopsEarly() {
		PCStable pc = new PCStable(alarm.oracle(), alarm.names).setMaxConditioningSize(0);
		Pdag graph = pc.learn();
		assertEquals(1, pc.getLevelsRun());
		// only marginal independencies removed: a superset of the true skeleton
		assertTrue(skeleton(graph).containsAll(skeleton(alarm.trueDag())));
	}

	// ------------------------------------------------------------------ data

	@Test
	public void asiaDataRecoversTheTrueCpdag() {
		for (long seed : new long[] { SEED, 1, 2, 3 }) {
			int[][] data = asia.sample(ASIA_ROWS, seed);
			PCStable pc = new PCStable(
					new ContingencyTest(data, asia.arities, null, Statistic.G_SQUARED), asia.names)
							.setAlpha(0.01);
			Pdag cpdag = pc.learn();
			System.out.println("PC-stable on Asia, " + ASIA_ROWS + " rows, seed " + seed
					+ ", alpha 0.01: " + cpdag + ", " + pc.getTestCount() + " tests");
			assertEquals("seed " + seed, ASIA_CPDAG, cpdag.getEdges());
			assertTrue(pc.getConflicts().isEmpty());
		}
	}

	@Test
	public void alarmSkeletonPrecisionAndRecallAt10kRows() {
		for (Statistic statistic : Statistic.values()) {
			PCStable pc = new PCStable(
					new ContingencyTest(alarmData, alarm.arities, null, statistic), alarm.names)
							.setAlpha(0.05);
			long start = System.nanoTime();
			Pdag cpdag = pc.learn();
			long millis = (System.nanoTime() - start) / 1000000;
			Set<String> learned = skeleton(cpdag);
			Set<String> truth = skeleton(alarm.trueDag());
			Set<String> common = new TreeSet<String>(learned);
			common.retainAll(truth);
			double precision = common.size() / (double) learned.size();
			double recall = common.size() / (double) truth.size();
			System.out.println(String.format(Locale.ROOT,
					"PC-stable (%s) on Alarm, %d rows, alpha 0.05: skeleton precision %.3f, recall"
							+ " %.3f (%d learned, %d true), %d tests, %d ms",
					statistic, ALARM_ROWS, precision, recall, learned.size(), truth.size(),
					pc.getTestCount(), millis));
			assertTrue(statistic + " precision " + precision, precision >= 0.9);
			assertTrue(statistic + " recall " + recall, recall >= 0.85);
		}
	}

	@Test
	public void resultDoesNotDependOnTheVariableOrder() {
		List<String> reference = new PCStable(
				new ContingencyTest(alarmData, alarm.arities, null, Statistic.G_SQUARED),
				alarm.names).learn().getEdges();
		Random random = new Random(SEED);
		for (int trial = 0; trial < 3; trial++) {
			List<Integer> permutation = new ArrayList<Integer>();
			for (int i = 0; i < alarm.names.size(); i++) {
				permutation.add(i);
			}
			Collections.shuffle(permutation, random);
			List<String> names = new ArrayList<String>();
			int[] arities = new int[permutation.size()];
			int[][] data = new int[alarmData.length][permutation.size()];
			for (int c = 0; c < permutation.size(); c++) {
				int original = permutation.get(c);
				names.add(alarm.names.get(original));
				arities[c] = alarm.arities[original];
				for (int r = 0; r < data.length; r++) {
					data[r][c] = alarmData[r][original];
				}
			}
			List<String> edges = new PCStable(
					new ContingencyTest(data, arities, null, Statistic.G_SQUARED), names).learn()
							.getEdges();
			assertEquals("permutation " + permutation, reference, edges);
		}
	}

	// ------------------------------------------------------------------ learning toolkit

	@Test
	public void algorithmControllerKeepsUndirectedEdgesAsMutualParents() {
		int[][] data = asia.sample(ASIA_ROWS, SEED);
		List<Node> variables = learningNodes(asia);
		new AlgorithmController(variables, data, null, data.length,
				new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE, "", "0.01" },
				false);
		LearningNode a = (LearningNode) variables.get(asia.names.indexOf("A"));
		LearningNode t = (LearningNode) variables.get(asia.names.indexOf("T"));
		LearningNode e = (LearningNode) variables.get(asia.names.indexOf("E"));
		assertTrue(a.getParents().contains(t));
		assertTrue(t.getParents().contains(a));
		assertTrue(e.getParents().contains(t));
		assertFalse(t.getParents().contains(e));

		List<Node> dagVariables = learningNodes(asia);
		new AlgorithmController(dagVariables, data, null, data.length,
				new String[] { "IC", AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG, "", "" },
				false);
		int arcs = 0;
		for (Node child : dagVariables) {
			for (Node parent : child.getParents()) {
				assertFalse(parent.getName() + " <-> " + child.getName(),
						parent.getParents().contains(child));
				arcs++;
			}
		}
		assertEquals(ASIA_CPDAG.size(), arcs);
	}

	/**
	 * Data from the Markov network A - B - C - D - A (A and C independent given B and D, B and D
	 * given A and C). Its CPDAG is the undirected 4-cycle, which no DAG represents, so
	 * PC-stable-DAG must fall back and say so in the log.
	 */
	@Test
	public void learnIntoLogsAnInconsistentDagExtension() {
		String[] names = { "A", "B", "C", "D" };
		int[][] rows = new int[16][4];
		int[] counts = new int[16];
		double[] weights = new double[16];
		double total = 0;
		for (int r = 0; r < 16; r++) {
			int agreements = 0;
			for (int v = 0; v < 4; v++) {
				rows[r][v] = (r >> v) & 1;
			}
			for (int v = 0; v < 4; v++) {
				agreements += rows[r][v] == rows[r][(v + 1) % 4] ? 1 : -1;
			}
			weights[r] = Math.exp(agreements);
			total += weights[r];
		}
		for (int r = 0; r < 16; r++) {
			counts[r] = (int) Math.round(1e6 * weights[r] / total);
		}
		final List<LogRecord> records = new ArrayList<LogRecord>();
		Handler handler = new Handler() {
			@Override
			public void publish(LogRecord record) {
				records.add(record);
			}

			@Override
			public void flush() {
			}

			@Override
			public void close() {
			}
		};
		PCStable.LOGGER.addHandler(handler);
		try {
			Pdag dag = PCStable.learnInto(binaryNodes(names), rows, counts, rows.length, "0.01",
					true, true);
			assertEquals(sorted("A|B", "A|D", "B|C", "C|D"), new ArrayList<String>(skeleton(dag)));
			assertTrue(dag.isFullyDirected());
		} finally {
			PCStable.LOGGER.removeHandler(handler);
		}
		assertEquals(1, records.size());
		assertEquals(Level.WARNING, records.get(0).getLevel());
		assertTrue(records.get(0).getMessage(), records.get(0).getMessage().contains("PC-stable-DAG"));
		assertFalse(((List<?>) records.get(0).getParameters()[0]).isEmpty());

		// the CPDAG itself is fine: the undirected 4-cycle, with no conflict to report
		records.clear();
		PCStable.LOGGER.addHandler(handler);
		try {
			Pdag cpdag = PCStable.learnInto(binaryNodes(names), rows, counts, rows.length, "0.01",
					true, false);
			assertEquals(sorted("A -- B", "A -- D", "B -- C", "C -- D"), cpdag.getEdges());
		} finally {
			PCStable.LOGGER.removeHandler(handler);
		}
		assertTrue(records.isEmpty());
	}

	@Test(expected = IllegalArgumentException.class)
	public void aSignificanceLevelOutsideZeroOneIsRejected() {
		PCStable.parseAlpha("5");
	}

	@Test
	public void blankParameterMeansTheDefaultSignificanceLevel() {
		assertEquals(PCStable.DEFAULT_ALPHA, PCStable.parseAlpha(" "), 0);
		assertEquals(0.01, PCStable.parseAlpha("0.01"), 0);
	}

	// ------------------------------------------------------------------ helpers

	private static List<Node> binaryNodes(String... names) {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < names.length; i++) {
			LearningNode node = new LearningNode(names[i], i);
			node.setPos(i);
			node.setParticipa(true);
			node.adicionaEstado("s0");
			node.adicionaEstado("s1");
			list.add(node);
		}
		return list;
	}

	private static List<Node> learningNodes(SampledNetwork network) {
		List<Node> list = new ArrayList<Node>();
		for (int i = 0; i < network.names.size(); i++) {
			LearningNode node = new LearningNode(network.names.get(i), i);
			node.setPos(i);
			node.setParticipa(true);
			for (int s = 0; s < network.arities[i]; s++) {
				node.adicionaEstado("s" + s);
			}
			list.add(node);
		}
		return list;
	}

	/** Unordered adjacent pairs, as "a|b" with a &lt; b. */
	static Set<String> skeleton(Pdag g) {
		Set<String> pairs = new TreeSet<String>();
		List<String> names = g.getNames();
		for (int i = 0; i < g.size(); i++) {
			for (int j = i + 1; j < g.size(); j++) {
				if (g.isAdjacent(i, j)) {
					String a = names.get(i);
					String b = names.get(j);
					pairs.add(a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a);
				}
			}
		}
		return pairs;
	}

	/** Unshielded colliders x -&gt; z &lt;- y, as "x>z<y" with x &lt; y. */
	static Set<String> vStructures(Pdag g) {
		Set<String> result = new TreeSet<String>();
		List<String> names = g.getNames();
		for (int z = 0; z < g.size(); z++) {
			for (int x = 0; x < g.size(); x++) {
				for (int y = 0; y < g.size(); y++) {
					if (x != y && names.get(x).compareTo(names.get(y)) < 0 && g.isDirected(x, z)
							&& g.isDirected(y, z) && !g.isAdjacent(x, y)) {
						result.add(names.get(x) + ">" + names.get(z) + "<" + names.get(y));
					}
				}
			}
		}
		return result;
	}

	static boolean isAcyclic(Pdag g) {
		int n = g.size();
		boolean[] removed = new boolean[n];
		for (int step = 0; step < n; step++) {
			int found = -1;
			for (int v = 0; v < n && found < 0; v++) {
				if (removed[v]) {
					continue;
				}
				boolean hasParent = false;
				for (int u = 0; u < n; u++) {
					hasParent |= !removed[u] && g.isDirected(u, v);
				}
				if (!hasParent) {
					found = v;
				}
			}
			if (found < 0) {
				return false;
			}
			removed[found] = true;
		}
		return true;
	}

	/** #884: a test with too few rows per degree of freedom is taken as independence. */
	@Test
	public void tooFewRowsPerDegreeOfFreedomSeparate() {
		// four rows with x = y: G2 = 8 ln 2 = 5.55 on 1 df, p = 0.019 < 0.05, so a dependence
		int[][] rows = { { 0, 0 }, { 0, 0 }, { 1, 1 }, { 1, 1 } };
		ContingencyTest test = new ContingencyTest(rows, new int[] { 2, 2 }, null, Statistic.G_SQUARED);
		List<String> names = Arrays.asList("x", "y");
		assertTrue(new PCStable(test, names).setAlpha(0.05).learn().isAdjacent(0, 1));
		assertTrue(new PCStable(test, names).setAlpha(0.05).setMinRowsPerDegreeOfFreedom(4).learn().isAdjacent(0, 1));
		// 4 rows < 5 per df: not enough data to show the dependence
		PCStable sparse = new PCStable(test, names).setAlpha(0.05).setMinRowsPerDegreeOfFreedom(5);
		assertFalse(sparse.learn().isAdjacent(0, 1));
		assertEquals(5, sparse.getMinRowsPerDegreeOfFreedom(), 0);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rowsPerDegreeOfFreedomIsFinite() {
		ContingencyTest test = new ContingencyTest(new int[][] { { 0, 0 } }, new int[] { 2, 2 }, null,
				Statistic.G_SQUARED);
		new PCStable(test, Arrays.asList("x", "y")).setMinRowsPerDegreeOfFreedom(Double.POSITIVE_INFINITY);
	}

	@Test(expected = IllegalArgumentException.class)
	public void rowsPerDegreeOfFreedomIsNotNegative() {
		ContingencyTest test = new ContingencyTest(new int[][] { { 0, 0 } }, new int[] { 2, 2 }, null,
				Statistic.G_SQUARED);
		new PCStable(test, Arrays.asList("x", "y")).setMinRowsPerDegreeOfFreedom(-1);
	}

	/** #884: the toolkit path needs 5 rows per degree of freedom before a test shows a dependence. */
	@Test
	public void learnIntoNeedsFiveRowsPerDegreeOfFreedom() {
		int[][] rows = { { 0, 0 }, { 1, 1 } };
		// 4 rows with x = y: dependent at 0.05 (p = 0.019) but fewer than 5 rows for 1 df
		assertTrue(skeleton(PCStable.learnInto(binaryNodes("x", "y"), rows, new int[] { 2, 2 }, 2, "0.05",
				true, false)).isEmpty());
		// 6 rows: enough, and p = 0.0014
		assertEquals(Collections.singleton("x|y"), skeleton(PCStable.learnInto(binaryNodes("x", "y"), rows,
				new int[] { 3, 3 }, 2, "0.05", true, false)));
	}

	/** #2266: the toolkit parameter is alpha, then optionally rows=K; rows=0 lifts the limit. */
	@Test
	public void theToolkitParameterTakesRowsPerDegreeOfFreedom() {
		assertEquals(PCStable.TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM, PCStable.parseRowsPerDegreeOfFreedom("0.01"), 0);
		assertEquals(PCStable.TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM, PCStable.parseRowsPerDegreeOfFreedom(null), 0);
		assertEquals(0, PCStable.parseRowsPerDegreeOfFreedom("0.01, rows=0"), 0);
		assertEquals(10, PCStable.parseRowsPerDegreeOfFreedom(", ROWS = 10"), 0);
		assertEquals(0.01, PCStable.parseAlpha("0.01, rows=0"), 0);
		assertEquals(PCStable.DEFAULT_ALPHA, PCStable.parseAlpha(", rows=0"), 0);
		for (String bad : new String[] { "0.01, depth=3", "0.01, rows=-1", "0.01, rows=many", "0.01, rows",
				"0.01, rows=Infinity", "0.01, rows=NaN" }) {
			try {
				PCStable.parseRowsPerDegreeOfFreedom(bad);
				throw new AssertionError("accepted " + bad);
			} catch (IllegalArgumentException expected) {
				// the message names the option
			}
		}
		// rows=0 keeps the arc the default rule drops at 4 rows (learnIntoNeedsFiveRowsPerDegreeOfFreedom)
		int[][] rows = { { 0, 0 }, { 1, 1 } };
		assertEquals(Collections.singleton("x|y"), skeleton(PCStable.learnInto(binaryNodes("x", "y"), rows,
				new int[] { 2, 2 }, 2, "0.05, rows=0", true, false)));
	}
}
