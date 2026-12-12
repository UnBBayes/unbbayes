package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.constraint.ContingencyTest;
import unbbayes.learning.constraint.MaxMinParentsChildren;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.Scores;
import unbbayes.learning.search.HillClimbingSearch;
import unbbayes.learning.search.MaxMinHillClimbing;
import unbbayes.learning.search.SearchResult;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * MMHC (issue #832): the max-min skeleton on a small network with exact counts (a known answer),
 * the search limited to it, MMHC against unrestricted hill climbing on data sampled from Asia and
 * Alarm, constraints, missing values, and the learning toolkit.
 */
public class MaxMinHillClimbingTest {

	private static final long SEED = 832L;

	private static ProbabilisticNetwork asia;
	private static ProbabilisticNetwork alarm;
	private static int[][] asiaRows;
	private static int[][] alarmRows;

	@BeforeClass
	public static void sample() throws Exception {
		asia = KnownNetworks.load("asia");
		alarm = KnownNetworks.load("alarm");
		asiaRows = KnownNetworks.sample(asia, 2000, SEED);
		alarmRows = KnownNetworks.sample(alarm, 2000, SEED);
	}

	// ---------------------------------------------------------------- known answer

	private static final String[] NAMES = { "X", "Y", "Z", "W" };
	private static final int X = 0, Y = 1, Z = 2, W = 3;

	/** Exact counts of X -&gt; Z &lt;- Y, Z -&gt; W; returned as {rows, counts}. */
	private static int[][][] collider() {
		// X and Y uniform and independent, 2,000 cases per (x, y); P(Z=1 | x, y) = .1, .5, .5, .9;
		// P(W=1 | z) = .2, .8
		double[] zGivenXy = { 0.1, 0.5, 0.5, 0.9 };
		double[] wGivenZ = { 0.2, 0.8 };
		int[][] rows = new int[16][];
		int[] counts = new int[16];
		int r = 0;
		for (int x = 0; x < 2; x++) {
			for (int y = 0; y < 2; y++) {
				for (int z = 0; z < 2; z++) {
					for (int w = 0; w < 2; w++) {
						double pz = z == 1 ? zGivenXy[2 * x + y] : 1 - zGivenXy[2 * x + y];
						double pw = w == 1 ? wGivenZ[z] : 1 - wGivenZ[z];
						rows[r] = new int[] { x, y, z, w };
						counts[r++] = (int) Math.round(2000 * pz * pw);
					}
				}
			}
		}
		return new int[][][] { rows, { counts } };
	}

	@Test
	public void theSkeletonOfAColliderAndAChildIsExact() {
		int[][][] data = collider();
		ContingencyTest test = new ContingencyTest(data[0], new int[] { 2, 2, 2, 2 }, data[1][0],
				ContingencyTest.Statistic.G_SQUARED);
		MaxMinParentsChildren mmpc = new MaxMinParentsChildren(test, Arrays.asList(NAMES));
		// X and Y are exactly independent, and W is independent of X and Y given Z
		assertArrayEquals(new int[] { Z }, mmpc.parentsAndChildren(X));
		assertArrayEquals(new int[] { Z }, mmpc.parentsAndChildren(Y));
		assertArrayEquals(new int[] { Z }, mmpc.parentsAndChildren(W));
		assertArrayEquals(new int[] { W, X, Y }, mmpc.parentsAndChildren(Z)); // in name order
		boolean[][] skeleton = mmpc.skeleton();
		boolean[][] expected = new boolean[4][4];
		for (int[] edge : new int[][] { { X, Z }, { Y, Z }, { Z, W } }) {
			expected[edge[0]][edge[1]] = true;
			expected[edge[1]][edge[0]] = true;
		}
		for (int i = 0; i < 4; i++) {
			assertArrayEquals(NAMES[i], expected[i], skeleton[i]);
		}
		assertTrue(mmpc.getTestCount() > 0);
	}

	@Test
	public void mmhcFindsTheColliderAndTheChild() {
		int[][][] data = collider();
		for (boolean tabu : new boolean[] { false, true }) {
			MaxMinHillClimbing mmhc = new MaxMinHillClimbing(NAMES, new int[] { 2, 2, 2, 2 }, data[0], data[1][0])
					.setTabu(tabu);
			SearchResult result = mmhc.learn();
			assertEquals(3, mmhc.getSkeletonEdgeCount());
			// the v-structure X -> Z <- Y is identified; Z -> W follows, since W -> Z would be another collider
			assertArrayEquals(new int[0], result.getParents()[X]);
			assertArrayEquals(new int[0], result.getParents()[Y]);
			assertArrayEquals(new int[] { X, Y }, result.getParents()[Z]);
			assertArrayEquals(new int[] { Z }, result.getParents()[W]);
		}
	}

	@Test
	public void theSkeletonDependsOnTheNamesNotTheColumnOrder() {
		int[][][] data = collider();
		int[] perm = { 3, 1, 0, 2 }; // new column c holds old column perm[c]
		String[] names = new String[4];
		int[][] rows = new int[data[0].length][4];
		for (int c = 0; c < 4; c++) {
			names[c] = NAMES[perm[c]];
			for (int r = 0; r < rows.length; r++) {
				rows[r][c] = data[0][r][perm[c]];
			}
		}
		MaxMinHillClimbing mmhc = new MaxMinHillClimbing(names, new int[] { 2, 2, 2, 2 }, rows, data[1][0]);
		mmhc.learn();
		// the skeleton is the same edges by name; the search breaks ties between score-equivalent
		// moves by column, so the orientation may differ (W -> Z first here)
		boolean[][] skeleton = mmhc.getSkeleton();
		for (int a = 0; a < 4; a++) {
			for (int b = 0; b < 4; b++) {
				boolean edge = names[a].equals("Z") != names[b].equals("Z");
				assertEquals(names[a] + " - " + names[b], edge, skeleton[a][b]);
			}
		}
	}

	@Test
	public void conditioningSizeZeroGivesTheMarginalSkeleton() {
		int[][][] data = collider();
		ContingencyTest test = new ContingencyTest(data[0], new int[] { 2, 2, 2, 2 }, data[1][0],
				ContingencyTest.Statistic.G_SQUARED);
		boolean[][] marginal = new MaxMinParentsChildren(test, Arrays.asList(NAMES)).setMaxConditioningSize(0)
				.skeleton();
		assertTrue("X and W are marginally dependent", marginal[X][W]);
		assertFalse("X and Y are marginally independent", marginal[X][Y]);
	}

	// ---------------------------------------------------------------- sampled networks

	@Test
	public void mmhcStaysInItsSkeletonAndScoresFewerFamilies() {
		StringBuilder report = new StringBuilder("MMHC against hill climbing, 2000 cases, seed " + SEED + ":");
		for (String network : new String[] { "asia", "alarm" }) {
			ProbabilisticNetwork net = network.equals("asia") ? asia : alarm;
			int[][] rows = network.equals("asia") ? asiaRows : alarmRows;
			String[] names = KnownNetworks.columns(net);
			int[] arities = new int[names.length];
			for (int i = 0; i < names.length; i++) {
				arities[i] = net.getNodeAt(i).getStatesSize();
			}
			Map<String, TreeSet<String>> truth = KnownNetworks.structure(net.getNodes());
			for (String scoreName : new String[] { "BIC", "BDEU:10" }) {
				MaxMinHillClimbing mmhc = new MaxMinHillClimbing(names, arities, rows, null)
						.setScore(Scores.parse(scoreName));
				SearchResult result = mmhc.learn();
				boolean[][] skeleton = mmhc.getSkeleton();
				int[][] parents = result.getParents();
				for (int child = 0; child < parents.length; child++) {
					for (int parent : parents[child]) {
						assertTrue(names[parent] + " -> " + names[child] + " is outside the skeleton",
								skeleton[parent][child]);
					}
				}
				DecomposableScore score = new DataScore(ScoresTest.data(net, rows), Scores.parse(scoreName));
				SearchResult hc = new HillClimbingSearch(score).search();
				assertTrue(network + " " + scoreName, result.getCacheMisses() < hc.getCacheMisses());
				int mmhcShd = shd(truth, result, names, false);
				int hcShd = shd(truth, hc, names, false);
				int mmhcSkeleton = shd(truth, result, names, true);
				report.append(String.format(Locale.ROOT,
						"%n  %-5s %-7s mmhc %.2f (SHD %d, skeleton %d; %d skeleton edges, %d tests, %d families)"
								+ "  hc %.2f (SHD %d, %d families)",
						network, scoreName, result.getScore(), mmhcShd, mmhcSkeleton, mmhc.getSkeletonEdgeCount(),
						mmhc.getTestCount(), result.getCacheMisses(), hc.getScore(), hcShd, hc.getCacheMisses()));
				// MMHC should be about as accurate as hill climbing over every arc
				assertTrue(report.toString(), mmhcShd <= hcShd + 3);
			}
		}
		System.out.println(report);
	}

	// ---------------------------------------------------------------- constraints and data

	@Test
	public void requiredArcsOutsideTheSkeletonAreKeptAndForbiddenOnesAvoided() {
		int[][][] data = collider();
		MaxMinHillClimbing mmhc = new MaxMinHillClimbing(NAMES, new int[] { 2, 2, 2, 2 }, data[0], data[1][0])
				.setConstraints(new StructureConstraints().require("X", "Y").forbid("Z", "W").forbid("W", "Z"));
		SearchResult result = mmhc.learn();
		assertFalse(mmhc.getSkeleton()[X][Y]);
		List<String> arcs = arcs(result);
		assertTrue(arcs.toString(), arcs.contains("X -> Y"));
		assertFalse(arcs.toString(), arcs.contains("Z -> W") || arcs.contains("W -> Z"));
	}

	@Test
	public void rowsWithAMissingValueAreLeftOut() {
		int[][][] data = collider();
		int[][] rows = Arrays.copyOf(data[0], data[0].length + 2);
		int[] counts = Arrays.copyOf(data[1][0], data[1][0].length + 2);
		rows[rows.length - 2] = new int[] { 1, -1, 0, 0 };
		rows[rows.length - 1] = new int[] { -1, 0, 1, 1 };
		counts[counts.length - 2] = 500;
		counts[counts.length - 1] = 500;
		MaxMinHillClimbing mmhc = new MaxMinHillClimbing(NAMES, new int[] { 2, 2, 2, 2 }, rows, counts);
		assertEquals(2, mmhc.getDroppedRowCount());
		assertEquals(Arrays.asList("X -> Z", "Y -> Z", "Z -> W"), arcs(mmhc.learn()));
		try {
			new MaxMinHillClimbing(NAMES, new int[] { 2, 2, 2, 2 }, new int[][] { { 0, 0, 0, 2 } }, null);
			fail("state 2 of a binary variable");
		} catch (IllegalArgumentException expected) {
			// ok
		}
		try {
			mmhc.setAlpha(1.5);
			fail("alpha 1.5");
		} catch (IllegalArgumentException expected) {
			// ok
		}
	}

	// ---------------------------------------------------------------- through the learning toolkit

	@Test
	public void mmhcRunsThroughTheAlgorithmController() {
		for (String param : new String[] { "", "alpha=0.01, tabu=10", "maxCond=2; restarts=2 seed=1" }) {
			List<Node> variables = KnownNetworks.learningVariables(asia);
			new AlgorithmController(variables, asiaRows, null, asiaRows.length,
					new String[] { "Scoring", "MMHC", "BIC", param }, false,
					new StructureConstraints().require("A", "T"));
			assertTrue(KnownNetworks.isAcyclic(variables));
			Map<String, TreeSet<String>> learned = KnownNetworks.structure(variables);
			assertTrue(param, learned.get("T").contains("A"));
			int skeleton = HillClimbingBDeuTest.shd(KnownNetworks.structure(asia.getNodes()), learned, true);
			System.out.println("MMHC through AlgorithmController, Asia, BIC, \"" + param + "\": skeleton SHD "
					+ skeleton + " " + learned);
			assertTrue(param + ": " + skeleton, skeleton <= 3);
		}
		for (String bad : new String[] { "alpha=2", "alpha=x", "maxCond=x", "beta=1" }) {
			try {
				new AlgorithmController(KnownNetworks.learningVariables(asia), asiaRows, null, asiaRows.length,
						new String[] { "Scoring", "MMHC", "BIC", bad }, false);
				fail(bad);
			} catch (IllegalArgumentException expected) {
				// ok
			}
		}
	}

	@Test
	public void theToolkitLearnsWithMmhc() {
		List<unbbayes.prs.bn.LearningNode> variables = new java.util.ArrayList<unbbayes.prs.bn.LearningNode>();
		for (Node node : KnownNetworks.learningVariables(asia)) {
			variables.add((unbbayes.prs.bn.LearningNode) node);
		}
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, variables);
		learner.setData(variables, asiaRows, null, asiaRows.length, false);
		learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "MMHC", "BDEU:10", "" });
		learner.setStructureConstraints(new StructureConstraints().forbid("T", "E"));
		learner.buildNet(true);
		assertTrue(KnownNetworks.isAcyclic(variables));
		Map<String, TreeSet<String>> learned = KnownNetworks.structure(variables);
		assertFalse(learned.toString(), learned.get("E").contains("T"));
	}

	// ---------------------------------------------------------------- helpers

	private static List<String> arcs(SearchResult result) {
		List<String> arcs = new java.util.ArrayList<String>();
		for (String[] arc : result.getArcs()) {
			arcs.add(arc[0] + " -> " + arc[1]);
		}
		java.util.Collections.sort(arcs);
		return arcs;
	}

	private static int shd(Map<String, TreeSet<String>> truth, SearchResult result, String[] names,
			boolean skeletonOnly) {
		Map<String, TreeSet<String>> learned = new java.util.HashMap<String, TreeSet<String>>();
		for (String name : names) {
			learned.put(name, new TreeSet<String>());
		}
		for (String[] arc : result.getArcs()) {
			learned.get(arc[1]).add(arc[0]);
		}
		return HillClimbingBDeuTest.shd(truth, learned, skeletonOnly);
	}
}
