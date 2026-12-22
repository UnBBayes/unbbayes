package unbbayes.learning.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.AlgorithmController;
import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.Pdag;
import unbbayes.learning.constraint.SampledNetwork;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.DiscreteData;
import unbbayes.learning.score.Scores;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/** Greedy equivalence search (#830), checked against networks with a known structure. */
public class GreedyEquivalenceSearchTest {

	/** Asia's equivalence class: the arcs into E and D are compelled, the rest are not. */
	private static final List<String> ASIA_CPDAG = sorted("A -- T", "B -- S", "L -- S", "B -> D", "E -> D",
			"E -> X", "L -> E", "T -> E");
	/** Enough rows for BIC to find Asia's weak A - T dependence (found with every seed at 50,000). */
	private static final int ASIA_ROWS = 50000;
	private static final long SEED = 378;

	private static SampledNetwork asia;
	private static SampledNetwork alarm;
	private static int[][] asiaData;

	@BeforeClass
	public static void loadNetworks() throws Exception {
		asia = SampledNetwork.load("asia.net");
		alarm = SampledNetwork.load("alarm.net");
		asiaData = asia.sample(ASIA_ROWS, SEED);
	}

	private static List<String> sorted(String... edges) {
		List<String> list = new ArrayList<String>(Arrays.asList(edges));
		Collections.sort(list);
		return list;
	}

	private static DecomposableScore bic(SampledNetwork network, int[][] rows) {
		return new DataScore(new DiscreteData(network.names.toArray(new String[0]), network.arities, rows, null),
				Scores.parse("BIC"));
	}

	private static int[][] trueParents(SampledNetwork network) {
		int[][] parents = new int[network.names.size()][];
		for (int i = 0; i < parents.length; i++) {
			parents[i] = new int[network.parents.get(i).size()];
			int k = 0;
			for (int p : network.parents.get(i)) {
				parents[i][k++] = p;
			}
		}
		return parents;
	}

	// ------------------------------------------------------------------ CPDAG of a DAG

	@Test
	public void toCpdagKeepsOnlyCompelledArcs() {
		Pdag chain = new Pdag(Arrays.asList("A", "B", "C"));
		chain.addDirected("A", "B");
		chain.addDirected("B", "C");
		assertEquals(sorted("A -- B", "B -- C"), chain.toCpdag().getEdges());

		Pdag collider = new Pdag(Arrays.asList("A", "B", "C", "D"));
		collider.addDirected("A", "C");
		collider.addDirected("B", "C");
		collider.addDirected("C", "D");
		// the v-structure is kept, and Meek's R1 orients C -> D
		assertEquals(sorted("A -> C", "B -> C", "C -> D"), collider.toCpdag().getEdges());

		assertEquals(ASIA_CPDAG, asia.trueDag().toCpdag().getEdges());
	}

	// ------------------------------------------------------------------ known answers

	/** With enough data and BIC, GES finds Asia's equivalence class, whatever the seed. */
	@Test
	public void asiaDataGiveTheTrueEquivalenceClass() {
		for (long seed : new long[] { SEED, 1, 2, 3 }) {
			int[][] data = seed == SEED ? asiaData : asia.sample(ASIA_ROWS, seed);
			DecomposableScore score = bic(asia, data);
			GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(score).search();
			assertEquals("seed " + seed, ASIA_CPDAG, result.getCpdag().getEdges());
			// the class's score is the true DAG's score, and every step raised it
			assertEquals(score.score(trueParents(asia)), result.getScore(), 1e-6);
			double[] trace = result.getTrace();
			for (int i = 1; i < trace.length; i++) {
				assertTrue("step " + i, trace[i] > trace[i - 1]);
			}
			// one score per step: Inserts, Deletes and the turning phase's Turns (#1091)
			assertEquals(result.getInserts() + result.getDeletes() + result.getTurns() + 1, trace.length);
			assertTrue(result.getDag().isFullyDirected());
			assertTrue(result.getCpdag().toDag().isConsistent());
		}
	}

	/** Alarm (37 variables), 10,000 rows: most of the skeleton, few extra edges. */
	@Test
	public void alarmSkeletonPrecisionAndRecall() {
		DecomposableScore score = bic(alarm, alarm.sample(10000, SEED));
		GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(score).search();
		Pdag learned = result.getCpdag();
		Pdag truth = alarm.trueDag();
		int found = 0;
		for (int i = 0; i < truth.size(); i++) {
			for (int j = i + 1; j < truth.size(); j++) {
				if (truth.isAdjacent(i, j) && learned.isAdjacent(i, j)) {
					found++;
				}
			}
		}
		double precision = (double) found / learned.getEdgeCount();
		double recall = (double) found / truth.getEdgeCount();
		// measured: 0.917 and 0.957 (48 learned edges, 46 true)
		assertTrue("precision " + precision, precision >= 0.85);
		assertTrue("recall " + recall, recall >= 0.9);
		// greedy, so on finite data it can stop below the true score (measured: 0.64% below), not far
		double trueScore = score.score(trueParents(alarm));
		assertTrue(result.getScore() + " vs " + trueScore, result.getScore() > trueScore - 0.01 * Math.abs(trueScore));
	}

	/** Ties are broken by name, so permuting the columns changes nothing. */
	@Test
	public void resultDoesNotDependOnTheColumnOrder() {
		int[][] data = asia.sample(10000, SEED);
		List<String> reference = new GreedyEquivalenceSearch(bic(asia, data)).search().getCpdag().getEdges();
		Random random = new Random(SEED);
		int n = asia.names.size();
		for (int round = 0; round < 3; round++) {
			List<Integer> permutation = new ArrayList<Integer>();
			for (int i = 0; i < n; i++) {
				permutation.add(i);
			}
			Collections.shuffle(permutation, random);
			String[] names = new String[n];
			int[] arities = new int[n];
			for (int c = 0; c < n; c++) {
				names[c] = asia.names.get(permutation.get(c));
				arities[c] = asia.arities[permutation.get(c)];
			}
			int[][] permuted = new int[data.length][n];
			for (int r = 0; r < data.length; r++) {
				for (int c = 0; c < n; c++) {
					permuted[r][c] = data[r][permutation.get(c)];
				}
			}
			DecomposableScore score = new DataScore(new DiscreteData(names, arities, permuted, null),
					Scores.parse("BIC"));
			assertEquals("permutation " + permutation, reference,
					new GreedyEquivalenceSearch(score).search().getCpdag().getEdges());
		}
	}

	// ------------------------------------------------------------------ options

	/** A causal order that agrees with Asia orients the edges the data leave undirected. */
	@Test
	public void anOrderOrientsTheUndirectedEdges() {
		StructureConstraints order = new StructureConstraints()
				.addTier(Arrays.asList("A", "S"))
				.addTier(Arrays.asList("T", "L", "B"))
				.addTier(Arrays.asList("E"))
				.addTier(Arrays.asList("X", "D"));
		GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(bic(asia, asiaData))
				.setConstraints(order).search();
		assertEquals(asia.trueDag().getEdges(), result.getCpdag().getEdges());
		assertEquals(sorted("A -> T", "S -> B", "S -> L"), sorted(result.getOrientedByConstraints().toArray(new String[0])));
	}

	/** Forbidden and required arcs hold even when the data disagree. */
	@Test
	public void requiredAndForbiddenArcsHold() {
		StructureConstraints knowledge = new StructureConstraints()
				.forbidEither("L", "S") // a true edge
				.require("A", "X") // not in the network
				.forbid("E", "D"); // a true arc, in its true direction
		GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(bic(asia, asiaData))
				.setConstraints(knowledge).search();
		Pdag g = result.getCpdag();
		assertFalse(g.isAdjacent("L", "S"));
		assertTrue(g.isDirected("A", "X"));
		for (String[] arc : directedArcs(g)) {
			assertTrue(arc[0] + " -> " + arc[1], knowledge.isAllowed(arc[0], arc[1]));
		}
		// every DAG of the result keeps the constraints once its undirected edges are oriented
		Pdag dag = result.getDag();
		assertTrue(dag.isDirected("A", "X"));
		assertFalse(dag.isDirected("E", "D"));
	}

	@Test
	public void parentLimitAndStepLimit() {
		GreedyEquivalenceSearch.Result limited = new GreedyEquivalenceSearch(bic(asia, asiaData)).setMaxParents(1)
				.search();
		Pdag dag = limited.getDag();
		for (String name : dag.getNames()) {
			assertTrue(name + " " + dag.getParents(name), dag.getParents(name).size() <= 1);
		}

		GreedyEquivalenceSearch.Result none = new GreedyEquivalenceSearch(bic(asia, asiaData)).setMaxSteps(0)
				.search();
		assertEquals(0, none.getCpdag().getEdgeCount());
		assertEquals(1, none.getTrace().length);
	}

	// ------------------------------------------------------------------ learning toolkit

	@Test
	public void algorithmControllerReturnsTheClassOrADag() {
		List<Node> cpdag = learningNodes(asia);
		new AlgorithmController(cpdag, asiaData, null, asiaData.length,
				new String[] { "Scoring", AlgorithmController.SCORING_ALGORITHMS.GES.name(), "BIC", "" }, false);
		LearningNode a = node(cpdag, "A");
		LearningNode t = node(cpdag, "T");
		LearningNode e = node(cpdag, "E");
		// undirected A - T as mutual parents; T -> E directed
		assertTrue(a.getParents().contains(t));
		assertTrue(t.getParents().contains(a));
		assertTrue(e.getParents().contains(t));
		assertFalse(t.getParents().contains(e));

		List<Node> dag = learningNodes(asia);
		new AlgorithmController(dag, asiaData, null, asiaData.length,
				new String[] { "Scoring", AlgorithmController.SCORING_ALGORITHMS.GES_DAG.name(), "BIC", "" }, false);
		int arcs = 0;
		for (Node child : dag) {
			for (Node parent : child.getParents()) {
				assertFalse(parent.getName() + " <-> " + child.getName(), parent.getParents().contains(child));
				arcs++;
			}
		}
		assertEquals(ASIA_CPDAG.size(), arcs);

		List<Node> constrained = learningNodes(asia);
		new AlgorithmController(constrained, asiaData, null, asiaData.length,
				new String[] { "Scoring", "GES", "BIC", "" }, false,
				new StructureConstraints().forbidEither("B", "S"));
		assertFalse(node(constrained, "B").getParents().contains(node(constrained, "S")));
		assertFalse(node(constrained, "S").getParents().contains(node(constrained, "B")));
	}

	/** Arcs set before learning (the learning window's Relations button) are kept as required arcs. */
	@Test
	public void parentsSetBeforeLearningAreKept() throws Exception {
		List<Node> variables = learningNodes(asia);
		node(variables, "X").addParent(node(variables, "A")); // not in the network
		new AlgorithmController(variables, asiaData, null, asiaData.length,
				new String[] { "Scoring", "GES", "BIC", "" }, false);
		assertTrue(node(variables, "X").getParents().contains(node(variables, "A")));
		assertFalse(node(variables, "A").getParents().contains(node(variables, "X")));
	}

	@Test(expected = IllegalArgumentException.class)
	public void unknownToolkitOptionsAreRejected() {
		new AlgorithmController(learningNodes(asia), asiaData, null, asiaData.length,
				new String[] { "Scoring", "GES", "BIC", "tabu=10" }, false);
	}

	// ------------------------------------------------------------------ helpers

	private static List<String[]> directedArcs(Pdag g) {
		List<String[]> arcs = new ArrayList<String[]>();
		for (String a : g.getNames()) {
			for (String b : g.getNames()) {
				if (!a.equals(b) && g.isDirected(a, b)) {
					arcs.add(new String[] { a, b });
				}
			}
		}
		return arcs;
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

	private static LearningNode node(List<Node> nodes, String name) {
		for (Node node : nodes) {
			if (node.getName().equals(name)) {
				return (LearningNode) node;
			}
		}
		throw new AssertionError("no node " + name);
	}
}
