package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.score.BicScore;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.DiscreteData;
import unbbayes.learning.score.Scores;
import unbbayes.learning.search.Dag;
import unbbayes.learning.search.HillClimbingSearch;
import unbbayes.learning.search.LocalSearch;
import unbbayes.learning.search.Move;
import unbbayes.learning.search.SearchResult;
import unbbayes.learning.search.TabuSearch;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Tabu search and hill climbing with restarts (issue #829) on data sampled from Asia and Alarm: tabu
 * search never scores below hill climbing, restarts never hurt, the constraints of #737 hold, and the
 * searches run through {@link AlgorithmController} and the learning toolkit. The scores and SHDs are
 * printed.
 */
public class LocalSearchTest {

	private static final long SEED = 829L;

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

	// ---------------------------------------------------------------- tabu against hill climbing

	@Test
	public void tabuIsAtLeastAsGoodAsHillClimbing() {
		StringBuilder report = new StringBuilder("Tabu search against hill climbing, 2000 cases, seed " + SEED + ":");
		for (String network : new String[] { "asia", "alarm" }) {
			ProbabilisticNetwork net = network.equals("asia") ? asia : alarm;
			int[][] rows = network.equals("asia") ? asiaRows : alarmRows;
			for (String scoreName : new String[] { "BIC", "BDEU:1", "AIC", "K2" }) {
				DecomposableScore score = new DataScore(ScoresTest.data(net, rows), Scores.parse(scoreName));
				SearchResult hc = new HillClimbingSearch(score).setMaxParents(4).search();
				SearchResult tabu = new TabuSearch(score).setMaxParents(4).search();
				SearchResult restarts = new HillClimbingSearch(score).setMaxParents(4).setRestarts(5)
						.setPerturbation(3).setSeed(SEED).search();
				assertTrue(network + " " + scoreName + ": tabu " + tabu.getScore() + " < hill climbing " + hc.getScore(),
						tabu.getScore() >= hc.getScore() - 1e-9);
				assertTrue(network + " " + scoreName + ": restarts lost score",
						restarts.getScore() >= hc.getScore() - 1e-9);
				assertTrue(Dag.fromParents(tabu.getParents()).isAcyclic());
				assertTrue(Dag.fromParents(restarts.getParents()).isAcyclic());
				assertEquals("the reported score is the structure's", score.score(tabu.getParents()), tabu.getScore(), 1e-6);
				// the trace starts at the empty network and reaches the best score
				double[] trace = tabu.getTrace();
				assertEquals(tabu.getMoves() + 1, trace.length);
				assertEquals(score.score(new int[net.getNodeCount()][0]), trace[0], 1e-6);
				assertEquals(tabu.getScore(), max(trace), 1e-9);
				Map<String, TreeSet<String>> truth = KnownNetworks.structure(net.getNodes());
				report.append(String.format(Locale.ROOT,
						"%n  %-5s %-7s hc %.2f (SHD %d, %d moves)  tabu %.2f (SHD %d, %d moves)  restarts %.2f (SHD %d)",
						network, scoreName, hc.getScore(), shd(truth, hc, net), hc.getMoves(), tabu.getScore(),
						shd(truth, tabu, net), tabu.getMoves(), restarts.getScore(), shd(truth, restarts, net)));
			}
		}
		System.out.println(report);
	}

	@Test
	public void tabuWalksThroughWorseStructures() {
		DecomposableScore score = new DataScore(ScoresTest.data(alarm, alarmRows), Scores.parse("BIC"));
		SearchResult hc = new HillClimbingSearch(score).search();
		SearchResult tabu = new TabuSearch(score).setTabuSize(20).setMaxNoImprovement(20).search();
		double[] trace = tabu.getTrace();
		// up to hill climbing's optimum both make the same moves
		for (int i = 0; i <= hc.getMoves(); i++) {
			assertEquals(hc.getTrace()[i], trace[i], 1e-9);
		}
		boolean wentDown = false;
		for (int i = 1; i < trace.length; i++) {
			wentDown |= trace[i] < trace[i - 1];
		}
		assertTrue("tabu should take a worsening move after the local optimum", wentDown);
		assertTrue(tabu.getMoves() >= hc.getMoves() + 20);
		assertTrue(tabu.getCacheHits() > tabu.getCacheMisses());
	}

	@Test
	public void restartsAreReproducible() {
		DecomposableScore score = new DataScore(ScoresTest.data(alarm, alarmRows), Scores.parse("BIC"));
		SearchResult first = new HillClimbingSearch(score).setRestarts(3).setPerturbation(5).setSeed(7).search();
		SearchResult second = new HillClimbingSearch(score).setRestarts(3).setPerturbation(5).setSeed(7).search();
		assertEquals(3, first.getRestarts());
		assertArrayEquals(first.getTrace(), second.getTrace(), 0);
		assertTrue(Arrays.deepEquals(first.getParents(), second.getParents()));
	}

	// ---------------------------------------------------------------- constraints and limits

	@Test
	public void searchesRespectTheConstraints() {
		DiscreteData data = ScoresTest.data(asia, asiaRows);
		DecomposableScore score = new DataScore(data, Scores.parse("BIC"));
		StructureConstraints constraints = new StructureConstraints().require("A", "X").forbid("S", "L")
				.forbidEither("B", "D").addTier(Arrays.asList("A", "S")).addTier(Arrays.asList("T", "L", "B"));
		for (SearchResult result : new SearchResult[] {
				new TabuSearch(score).setConstraints(constraints).search(),
				new HillClimbingSearch(score).setConstraints(constraints).setRestarts(5).setPerturbation(3).search() }) {
			int[][] parents = result.getParents();
			assertTrue(result.toString(), has(parents, data, "A", "X"));
			assertFalse(result.toString(), has(parents, data, "S", "L"));
			assertFalse(result.toString(), has(parents, data, "B", "D") || has(parents, data, "D", "B"));
			for (String later : new String[] { "T", "L", "B" }) {
				for (String earlier : new String[] { "A", "S" }) {
					assertFalse(result.toString(), has(parents, data, later, earlier));
				}
			}
		}
	}

	@Test
	public void theStartLosesForbiddenArcsAndKeepsRequiredOnes() {
		DiscreteData data = ScoresTest.data(asia, asiaRows);
		DecomposableScore score = new DataScore(data, Scores.parse("BIC"));
		int[][] start = new int[data.getVariableCount()][0];
		start[data.indexOf("D")] = new int[] { data.indexOf("A") };
		StructureConstraints constraints = new StructureConstraints().forbid("A", "D").require("A", "X");
		SearchResult result = new TabuSearch(score).setStart(start).setConstraints(constraints).setMaxMoves(0).search();
		assertEquals(result.toString(), 1, result.getDag().getArcCount());
		assertTrue(has(result.getParents(), data, "A", "X"));
		try {
			new TabuSearch(score).setConstraints(new StructureConstraints().require("A", "T").require("T", "A")).search();
			fail("a required cycle");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("cycle"));
		}
	}

	/** A start with more parents than the limit is trimmed, not kept (review of #836). */
	@Test
	public void theStartIsTrimmedToTheParentLimit() {
		int[][] rows = { { 0, 0, 0 }, { 1, 1, 1 }, { 0, 1, 1 }, { 1, 0, 0 } };
		DiscreteData data = new DiscreteData(new String[] { "A", "B", "C" }, new int[] { 2, 2, 2 }, rows, null);
		int[][] start = { {}, {}, { 1, 0 } };
		for (LocalSearch<?> search : new LocalSearch<?>[] { new TabuSearch(new DataScore(data, new BicScore())),
				new HillClimbingSearch(new DataScore(data, new BicScore())) }) {
			SearchResult result = search.setMaxParents(1).setStart(start).setMaxMoves(0).search();
			assertArrayEquals(new int[] { 1 }, result.getParents()[2]);
		}
	}

	@Test
	public void parentLimitsAndCandidateParentsHold() {
		DiscreteData data = ScoresTest.data(alarm, alarmRows);
		DecomposableScore score = new DataScore(data, Scores.parse("AIC"));
		SearchResult limited = new TabuSearch(score).setMaxParents(1).search();
		for (int[] parents : limited.getParents()) {
			assertTrue(parents.length <= 1);
		}
		int n = data.getVariableCount();
		boolean[][] candidates = new boolean[n][n];
		for (int i = 0; i + 1 < n; i++) {
			candidates[i][i + 1] = true; // a chain of allowed arcs
		}
		SearchResult chain = new HillClimbingSearch(score).setCandidateParents(candidates).search();
		for (int[] arc : chain.getDag().getArcs()) {
			assertEquals(chain.toString(), arc[0] + 1, arc[1]);
		}
	}

	@Test
	public void movesAndGraphs() {
		Dag dag = new Dag(3);
		new Move(Move.Type.ADD, 0, 1).applyTo(dag);
		new Move(Move.Type.ADD, 1, 2).applyTo(dag);
		assertTrue(dag.reachability()[0][2]);
		assertFalse(dag.reachability()[2][0]);
		Move reverse = new Move(Move.Type.REVERSE, 1, 2);
		reverse.applyTo(dag);
		assertTrue(dag.hasArc(2, 1));
		reverse.inverse().applyTo(dag);
		assertTrue(dag.hasArc(1, 2));
		assertEquals(new Move(Move.Type.DELETE, 0, 1), new Move(Move.Type.ADD, 0, 1).inverse());
		dag.addArc(2, 0);
		assertFalse(dag.isAcyclic());
	}

	// ---------------------------------------------------------------- through the learning toolkit

	@Test
	public void tabuRunsThroughTheAlgorithmController() {
		for (String metric : new String[] { "BIC", "MDL", "BDEU:10" }) {
			List<Node> variables = KnownNetworks.learningVariables(asia);
			new AlgorithmController(variables, asiaRows, null, asiaRows.length,
					new String[] { "Scoring", "Tabu", metric, "tabu=5, maxNoImprovement=15" }, false,
					new StructureConstraints().require("A", "T"));
			assertTrue(KnownNetworks.isAcyclic(variables));
			assertTrue(metric, KnownNetworks.structure(variables).get("T").contains("A"));
			int skeleton = HillClimbingBDeuTest.shd(KnownNetworks.structure(asia.getNodes()),
					KnownNetworks.structure(variables), true);
			System.out.println("Tabu through AlgorithmController, Asia, " + metric + ": skeleton SHD " + skeleton
					+ " " + KnownNetworks.structure(variables));
			// a larger equivalent sample size keeps weaker arcs
			assertTrue(metric + ": " + skeleton, skeleton <= (metric.startsWith("BDEU") ? 5 : 3));
		}
	}

	@Test
	public void hillClimbingWithoutOptionsIsTheOldSearch() {
		List<Node> viaController = KnownNetworks.learningVariables(asia);
		new AlgorithmController(viaController, asiaRows, null, asiaRows.length,
				new String[] { "Scoring", "HillClimbing", "MDL", "1" }, false);
		List<Node> old = KnownNetworks.learningVariables(asia);
		new HillClimbing(old, asiaRows, null, asiaRows.length, "MDL", null, false);
		assertEquals(KnownNetworks.structure(old), KnownNetworks.structure(viaController));

		// with restarts the new search runs; it is never worse than the old one
		List<Node> restarted = KnownNetworks.learningVariables(asia);
		new AlgorithmController(restarted, asiaRows, null, asiaRows.length,
				new String[] { "Scoring", "HillClimbing", "BIC", "restarts=5 perturb=2 seed=3" }, false);
		DecomposableScore bic = new DataScore(ScoresTest.data(asia, asiaRows), Scores.parse("BIC"));
		assertTrue(bic.score(parents(restarted)) >= bic.score(parents(old)) - 1e-6);
	}

	@Test
	public void theToolkitLearnsWithTabuAndANewScore() {
		List<LearningNode> variables = new ArrayList<LearningNode>();
		for (Node node : KnownNetworks.learningVariables(asia)) {
			variables.add((LearningNode) node);
		}
		TextModeLearningToolkit learner = new TextModeLearningToolkit(null, variables);
		learner.setData(variables, asiaRows, null, asiaRows.length, false);
		learner.setParadigmAlgorithmMetricParam(new String[] { "Scoring", "Tabu", "BIC", "" });
		learner.setStructureConstraints(new StructureConstraints().forbid("T", "E"));
		learner.buildNet(true);
		assertTrue(KnownNetworks.isAcyclic(variables));
		Map<String, TreeSet<String>> learned = KnownNetworks.structure(variables);
		assertFalse(learned.toString(), learned.get("E").contains("T"));
		assertTrue(learned.toString(), HillClimbingBDeuTest.shd(KnownNetworks.structure(asia.getNodes()), learned, true) <= 3);
	}

	@Test
	public void badOptionsAreRejected() {
		for (String bad : new String[] { "tabu", "tabu=x", "restart=3" }) {
			try {
				LocalSearchToolkit.parseOptions(bad);
				fail(bad);
			} catch (IllegalArgumentException expected) {
				// ok
			}
		}
		assertTrue(LocalSearchToolkit.parseOptions("1").isEmpty());
		assertEquals(Long.valueOf(4), LocalSearchToolkit.parseOptions("Restarts=4;seed=2").get("restarts"));
	}

	// ---------------------------------------------------------------- helpers

	private static boolean has(int[][] parents, DiscreteData data, String from, String to) {
		for (int parent : parents[data.indexOf(to)]) {
			if (parent == data.indexOf(from)) {
				return true;
			}
		}
		return false;
	}

	private static int[][] parents(List<Node> variables) {
		int[][] parents = new int[variables.size()][];
		for (int i = 0; i < variables.size(); i++) {
			List<Node> list = variables.get(i).getParents();
			parents[i] = new int[list.size()];
			for (int p = 0; p < list.size(); p++) {
				parents[i][p] = variables.indexOf(list.get(p));
			}
		}
		return parents;
	}

	private static int shd(Map<String, TreeSet<String>> truth, SearchResult result, ProbabilisticNetwork net) {
		Map<String, TreeSet<String>> learned = new java.util.HashMap<String, TreeSet<String>>();
		for (int i = 0; i < net.getNodeCount(); i++) {
			learned.put(net.getNodeAt(i).getName(), new TreeSet<String>());
		}
		for (String[] arc : result.getArcs()) {
			learned.get(arc[1]).add(arc[0]);
		}
		return HillClimbingBDeuTest.shd(truth, learned, false);
	}

	private static double max(double[] values) {
		double max = Double.NEGATIVE_INFINITY;
		for (double value : values) {
			max = Math.max(max, value);
		}
		return max;
	}
}
