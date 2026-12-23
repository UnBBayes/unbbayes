package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.Scores;
import unbbayes.learning.search.Dag;
import unbbayes.learning.search.GreedyEquivalenceSearch;
import unbbayes.learning.search.MaxMinHillClimbing;
import unbbayes.learning.search.HillClimbingSearch;
import unbbayes.learning.search.LocalSearch;
import unbbayes.learning.search.SearchResult;
import unbbayes.learning.search.TabuSearch;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The time budget of the structure learners (issue #1090): {@link LearningBudget} itself, and hill
 * climbing and tabu search under it. A zero budget gives a valid network marked as stopped early, a
 * generous one gives the unlimited result, a deadline that passes mid-run keeps the best so far, and a
 * cancel still throws.
 */
public class LearningBudgetTest {

	private static ProbabilisticNetwork asia;
	private static int[][] rows;

	@BeforeClass
	public static void sample() throws Exception {
		asia = KnownNetworks.load("asia");
		rows = KnownNetworks.sample(asia, 2000, 1090L);
	}

	private static DecomposableScore score() {
		return new DataScore(ScoresTest.data(asia, rows), Scores.parse("BIC"));
	}

	/** Both searches, fresh, on the same score. */
	private static LocalSearch<?>[] searches(DecomposableScore score) {
		return new LocalSearch<?>[] { new HillClimbingSearch(score).setRestarts(3).setSeed(7), new TabuSearch(score) };
	}

	// ---------------------------------------------------------------- the budget

	@Test
	public void unlimitedNeverExpires() {
		LearningBudget budget = LearningBudget.unlimited();
		assertFalse(budget.hasDeadline());
		assertFalse(budget.isExpired());
		assertFalse(budget.shouldStop());
		assertEquals(Long.MAX_VALUE, budget.remainingMillis());
	}

	@Test
	public void zeroIsExpiredAtOnce() {
		assertTrue(LearningBudget.ofSeconds(0).isExpired());
		assertTrue(LearningBudget.ofMillis(0).shouldStop());
		assertEquals(0, LearningBudget.ofMillis(0).remainingMillis());
	}

	@Test
	public void aLongBudgetIsNotExpired() {
		LearningBudget budget = LearningBudget.ofSeconds(3600);
		assertTrue(budget.hasDeadline());
		assertFalse(budget.isExpired());
		assertTrue(budget.remainingMillis() > 3_000_000L);
		// huge values saturate instead of overflowing into the past
		assertFalse(LearningBudget.ofSeconds(1e300).isExpired());
		assertFalse(LearningBudget.ofMillis(Long.MAX_VALUE).isExpired());
	}

	@Test
	public void badDurationsAreRefused() {
		for (double seconds : new double[] { -1, Double.NaN, Double.POSITIVE_INFINITY }) {
			try {
				LearningBudget.ofSeconds(seconds);
				fail("accepted " + seconds);
			} catch (IllegalArgumentException expected) {
				// refused
			}
		}
		try {
			LearningBudget.ofMillis(-1);
			fail("accepted -1 ms");
		} catch (IllegalArgumentException expected) {
			// refused
		}
	}

	@Test
	public void aCancelWinsOverTheDeadline() {
		CancelFlag flag = new CancelFlag();
		LearningBudget budget = LearningBudget.ofMillis(0).withCancelFlag(flag);
		assertTrue(budget.shouldStop());
		flag.cancel();
		try {
			budget.shouldStop();
			fail("a cancelled budget did not throw");
		} catch (LearningCancelledException expected) {
			// cancelled
		}
	}

	// ---------------------------------------------------------------- the searches

	@Test
	public void aZeroBudgetGivesTheStartWithItsRequiredArcs() {
		StructureConstraints constraints = new StructureConstraints().require("A", "X").forbid("S", "L");
		for (LocalSearch<?> search : searches(score())) {
			SearchResult result = search.setConstraints(constraints).setBudget(LearningBudget.ofMillis(0)).search();
			assertTrue(result.getAlgorithm(), result.isStoppedEarly());
			assertEquals(result.getAlgorithm(), 0, result.getMoves());
			assertTrue(Dag.fromParents(result.getParents()).isAcyclic());
			assertEquals("only the required arc", 1, result.getArcs().size());
			assertArrayEquals(new String[] { "A", "X" }, result.getArcs().get(0));
			assertTrue(result.toString(), result.toString().contains("stopped early"));
		}
	}

	@Test
	public void aGenerousBudgetGivesTheUnlimitedResult() {
		LocalSearch<?>[] unlimited = searches(score());
		LocalSearch<?>[] budgeted = searches(score());
		for (int i = 0; i < unlimited.length; i++) {
			SearchResult free = unlimited[i].search();
			SearchResult timed = budgeted[i].setBudget(LearningBudget.ofSeconds(600)).search();
			assertFalse(timed.isStoppedEarly());
			assertArrayEquals(free.getParents(), timed.getParents());
			assertEquals(free.getScore(), timed.getScore(), 0);
			assertEquals(free.getMoves(), timed.getMoves());
		}
	}

	@Test
	public void aDeadlineMidRunKeepsTheBestSoFar() {
		DecomposableScore data = score();
		SearchResult full = new HillClimbingSearch(data).search();
		assertTrue("the test needs a search of several moves", full.getMoves() >= 3);
		for (int run = 0; run < 2; run++) {
			// a score that sleeps, so a short budget runs out after a move or two
			DecomposableScore slow = slow(score(), 2);
			LocalSearch<?> search = run == 0 ? new HillClimbingSearch(slow) : new TabuSearch(slow);
			SearchResult result = search.setBudget(LearningBudget.ofMillis(150)).search();
			assertTrue(result.getAlgorithm(), result.isStoppedEarly());
			assertTrue(Dag.fromParents(result.getParents()).isAcyclic());
			// a real structure with the score it reports, and the best one the trace reached
			assertEquals(data.score(result.getParents()), result.getScore(), 1e-6);
			double best = Double.NEGATIVE_INFINITY;
			for (double s : result.getTrace()) {
				best = Math.max(best, s);
			}
			assertEquals(best, result.getScore(), 1e-9);
			if (run == 0) {
				// hill climbing only climbs: stopped early, it is below the full climb
				assertTrue(result.getMoves() < full.getMoves());
				assertTrue(result.getScore() <= full.getScore() + 1e-9);
			}
		}
	}

	@Test
	public void aCancelStillThrows() {
		for (int run = 0; run < 2; run++) {
			final CancelFlag flag = new CancelFlag();
			final AtomicInteger calls = new AtomicInteger();
			DecomposableScore cancelling = new Wrapped(score()) {
				@Override
				public double familyScore(int child, int[] parents) {
					if (calls.incrementAndGet() == 50) {
						flag.cancel();
					}
					return super.familyScore(child, parents);
				}
			};
			LocalSearch<?> search = run == 0 ? new HillClimbingSearch(cancelling) : new TabuSearch(cancelling);
			try {
				search.setBudget(LearningBudget.ofSeconds(600).withCancelFlag(flag)).search();
				fail("a cancelled search returned");
			} catch (LearningCancelledException expected) {
				// cancelled, not stopped early with a network
			}
		}
	}

	// ---------------------------------------------------------------- GES

	@Test
	public void gesWithAZeroBudgetKeepsTheRequiredArc() {
		GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(score())
				.setConstraints(new StructureConstraints().require("A", "X")).setBudget(LearningBudget.ofMillis(0))
				.search();
		assertTrue(result.isStoppedEarly());
		assertEquals(0, result.getInserts() + result.getDeletes() + result.getTurns());
		assertEquals("[A -> X]", result.getCpdag().getEdges().toString());
		assertTrue(result.toString(), result.toString().contains("stopped early"));
	}

	@Test
	public void gesWithAGenerousBudgetGivesTheUnlimitedResult() {
		GreedyEquivalenceSearch.Result free = new GreedyEquivalenceSearch(score()).search();
		GreedyEquivalenceSearch.Result timed = new GreedyEquivalenceSearch(score())
				.setBudget(LearningBudget.ofSeconds(600)).search();
		assertFalse(timed.isStoppedEarly());
		assertEquals(free.getCpdag().getEdges(), timed.getCpdag().getEdges());
		assertEquals(free.getScore(), timed.getScore(), 0);
		assertArrayEquals(free.getTrace(), timed.getTrace(), 0);
	}

	@Test
	public void gesStoppedMidRunReturnsAFinishedStep() {
		GreedyEquivalenceSearch.Result full = new GreedyEquivalenceSearch(score()).search();
		GreedyEquivalenceSearch.Result result = new GreedyEquivalenceSearch(slow(score(), 2))
				.setBudget(LearningBudget.ofMillis(150)).search();
		assertTrue(result.isStoppedEarly());
		int steps = result.getInserts() + result.getDeletes() + result.getTurns();
		assertTrue(steps < full.getInserts() + full.getDeletes() + full.getTurns());
		// the class is the one the last finished step left: its score ends the trace, which rises
		double[] trace = result.getTrace();
		assertEquals(steps + 1, trace.length);
		assertEquals(trace[trace.length - 1], result.getScore(), 1e-9);
		for (int i = 1; i < trace.length; i++) {
			assertTrue(trace[i] > trace[i - 1]);
		}
		result.getDag(); // has a consistent extension
	}

	@Test
	public void gesCancelStillThrows() {
		CancelFlag flag = new CancelFlag();
		flag.cancel();
		try {
			new GreedyEquivalenceSearch(score()).setBudget(LearningBudget.ofSeconds(600).withCancelFlag(flag)).search();
			fail("a cancelled GES returned");
		} catch (LearningCancelledException expected) {
			// cancelled
		}
	}

	// ---------------------------------------------------------------- MMHC

	private static MaxMinHillClimbing mmhc() {
		String[] names = KnownNetworks.columns(asia);
		int[] arities = new int[names.length];
		for (int i = 0; i < names.length; i++) {
			arities[i] = asia.getNode(names[i]).getStatesSize();
		}
		return new MaxMinHillClimbing(names, arities, rows, null);
	}

	@Test
	public void mmhcWithAZeroBudgetKeepsTheRequiredArc() {
		SearchResult result = mmhc().setConstraints(new StructureConstraints().require("A", "X"))
				.setBudget(LearningBudget.ofMillis(0)).learn();
		assertTrue(result.isStoppedEarly());
		assertEquals(1, result.getArcs().size());
		assertArrayEquals(new String[] { "A", "X" }, result.getArcs().get(0));
	}

	@Test
	public void mmhcWithAGenerousBudgetGivesTheUnlimitedResult() {
		MaxMinHillClimbing plain = mmhc();
		SearchResult free = plain.learn();
		MaxMinHillClimbing timedRun = mmhc().setBudget(LearningBudget.ofSeconds(600));
		SearchResult timed = timedRun.learn();
		assertFalse(timed.isStoppedEarly());
		assertArrayEquals(free.getParents(), timed.getParents());
		assertEquals(plain.getTestCount(), timedRun.getTestCount());
		assertEquals(plain.getSkeletonEdgeCount(), timedRun.getSkeletonEdgeCount());
	}

	/** Out of time in the search phase, after a finished skeleton: the best structure so far (#1090). */
	@Test
	public void mmhcStoppedInTheSearchKeepsItsSkeleton() {
		MaxMinHillClimbing full = mmhc();
		SearchResult unlimited = full.learn();
		// a score that sleeps 20 ms per family scored (the cache keeps repeats quick): the skeleton's tests
		// take a few ms, the start's 8 families about 160 ms, so the deadline falls in the search
		final unbbayes.learning.score.LocalScore bic = Scores.parse("BIC");
		MaxMinHillClimbing slow = mmhc().setScore(new unbbayes.learning.score.LocalScore() {
			public double score(double[][] counts) {
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				return bic.score(counts);
			}

			public String getName() {
				return bic.getName();
			}
		});
		SearchResult result = slow.setBudget(LearningBudget.ofMillis(200)).learn();
		assertTrue(result.isStoppedEarly());
		// the skeleton finished, so it is the unlimited run's; the search stopped short of its end
		assertEquals(full.getSkeletonEdgeCount(), slow.getSkeletonEdgeCount());
		assertTrue(result.getMoves() < unlimited.getMoves());
		assertTrue(Dag.fromParents(result.getParents()).isAcyclic());
		boolean[][] skeleton = slow.getSkeleton();
		int[][] parents = result.getParents();
		for (int child = 0; child < parents.length; child++) {
			for (int parent : parents[child]) {
				assertTrue("an arc outside the skeleton", skeleton[parent][child]);
			}
		}
	}

	@Test
	public void mmhcCancelStillThrows() {
		CancelFlag flag = new CancelFlag();
		flag.cancel();
		try {
			mmhc().setBudget(LearningBudget.ofSeconds(600).withCancelFlag(flag)).learn();
			fail("a cancelled MMHC returned");
		} catch (LearningCancelledException expected) {
			// cancelled
		}
	}

	// ---------------------------------------------------------------- K2 and the toolkits

	@Test
	public void k2WithAZeroBudgetKeepsItsRequiredParents() {
		List<Node> variables = KnownNetworks.learningVariables(asia);
		K2 run = K2.withBudget(variables, rows, null, rows.length, "MDL", "", false,
				new StructureConstraints().require("A", "T"), LearningBudget.ofMillis(0));
		assertTrue(run.isStoppedEarly());
		for (Node variable : variables) {
			if (variable.getName().equals("T")) {
				assertEquals(1, variable.getParents().size());
				assertEquals("A", variable.getParents().get(0).getName());
			} else {
				assertEquals(variable.getName(), 0, variable.getParents().size());
			}
		}
	}

	@Test
	public void k2WithAGenerousBudgetGivesTheUnlimitedResult() {
		List<Node> plain = KnownNetworks.learningVariables(asia);
		new K2(plain, rows, null, rows.length, "MDL", "", false);
		List<Node> timed = KnownNetworks.learningVariables(asia);
		assertFalse(K2.withBudget(timed, rows, null, rows.length, "MDL", "", false, null, LearningBudget.ofSeconds(600))
				.isStoppedEarly());
		assertEquals(parents(plain), parents(timed));
	}

	@Test
	public void k2CancelStillThrowsAndRestores() {
		List<Node> variables = KnownNetworks.learningVariables(asia);
		CancelFlag flag = new CancelFlag();
		flag.cancel();
		try {
			K2.withBudget(variables, rows, null, rows.length, "MDL", "", false, null,
					LearningBudget.ofSeconds(600).withCancelFlag(flag));
			fail("a cancelled K2 returned");
		} catch (LearningCancelledException expected) {
			assertEquals("[]", parents(variables).values().stream().filter(p -> !p.isEmpty()).collect(
					java.util.stream.Collectors.toList()).toString());
		}
	}

	/** Every algorithm that takes a budget, through the controller: out of time at once, it keeps the start. */
	@Test
	public void theControllerPassesTheBudgetOn() {
		for (String algorithm : new String[] { "K2", "HillClimbing", "Tabu", "GES_DAG", "MMHC" }) {
			String[] pamp = { AlgorithmController.PARADIGMS.Scoring.name(), algorithm, "BIC", "" };
			assertTrue(algorithm, AlgorithmController.supportsBudget(pamp));
			List<Node> variables = KnownNetworks.learningVariables(asia);
			AlgorithmController run = new AlgorithmController(variables, rows, null, rows.length, pamp, false,
					new StructureConstraints().require("A", "T"), LearningBudget.ofMillis(0));
			assertTrue(algorithm, run.isStoppedEarly());
			Map<String, List<String>> found = parents(variables);
			assertEquals(algorithm + " " + found, Arrays.asList("A"), found.get("T"));
			List<Node> free = KnownNetworks.learningVariables(asia);
			assertFalse(algorithm, new AlgorithmController(free, rows, null, rows.length, pamp, false, null,
					LearningBudget.ofSeconds(600)).isStoppedEarly());
		}
		assertFalse(AlgorithmController.supportsBudget(new String[] { "IC", "PC-stable", "", "" }));
	}

	private static Map<String, List<String>> parents(List<Node> variables) {
		Map<String, List<String>> ret = new TreeMap<String, List<String>>();
		for (Node variable : variables) {
			List<String> names = new ArrayList<String>();
			for (Node parent : variable.getParents()) {
				names.add(parent.getName());
			}
			ret.put(variable.getName(), names);
		}
		return ret;
	}

	/** @return the score, sleeping {@code millis} before each family score. */
	private static DecomposableScore slow(DecomposableScore base, final long millis) {
		return new Wrapped(base) {
			@Override
			public double familyScore(int child, int[] parents) {
				try {
					Thread.sleep(millis);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				return super.familyScore(child, parents);
			}
		};
	}

	/** A score that hands every call to another one. */
	private static class Wrapped implements DecomposableScore {
		private final DecomposableScore base;

		Wrapped(DecomposableScore base) {
			this.base = base;
		}

		public int getVariableCount() {
			return base.getVariableCount();
		}

		public String getVariableName(int variable) {
			return base.getVariableName(variable);
		}

		public double familyScore(int child, int[] parents) {
			return base.familyScore(child, parents);
		}

		public String getName() {
			return base.getName();
		}
	}
}
