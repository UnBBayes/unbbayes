package unbbayes.learning.search;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.learning.StructureConstraints;
import unbbayes.learning.constraint.SampledNetwork;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.DiscreteData;
import unbbayes.learning.score.Scores;

/** GES's turning phase and operator cache (#1091). */
public class GesTurningAndCachingTest {

	private static SampledNetwork asia;
	private static SampledNetwork alarm;

	@BeforeClass
	public static void loadNetworks() throws Exception {
		asia = SampledNetwork.load("asia.net");
		alarm = SampledNetwork.load("alarm.net");
	}

	private static DecomposableScore bic(SampledNetwork network, int rows, long seed) {
		return new DataScore(new DiscreteData(network.names.toArray(new String[0]), network.arities,
				network.sample(rows, seed), null), Scores.parse("BIC"));
	}

	private static void assertSameSearch(String what, GreedyEquivalenceSearch.Result expected,
			GreedyEquivalenceSearch.Result actual) {
		assertEquals(what, expected.getCpdag().getEdges(), actual.getCpdag().getEdges());
		assertArrayEquals(what, expected.getTrace(), actual.getTrace(), 0);
		assertEquals(what, expected.getInserts(), actual.getInserts());
		assertEquals(what, expected.getDeletes(), actual.getDeletes());
		assertEquals(what, expected.getTurns(), actual.getTurns());
	}

	// ------------------------------------------------------------------ operator cache

	/**
	 * The cache only skips work: on Asia and Alarm, with and without turning, the search takes the
	 * same steps as without it, and scores far fewer operators (Alarm, 1,000 rows: about 14,000
	 * against 90,000, measured).
	 */
	@Test
	public void cachingTakesTheSameStepsWithLessWork() {
		for (SampledNetwork network : new SampledNetwork[] { asia, alarm }) {
			for (long seed = 1; seed <= 3; seed++) {
				DecomposableScore score = bic(network, 1000, seed);
				for (boolean turning : new boolean[] { false, true }) {
					String what = network.names.size() + " variables, seed " + seed + ", turning " + turning;
					GreedyEquivalenceSearch.Result plain = new GreedyEquivalenceSearch(score).setTurning(turning)
							.setOperatorCaching(false).search();
					GreedyEquivalenceSearch.Result cached = new GreedyEquivalenceSearch(score).setTurning(turning).search();
					assertSameSearch(what, plain, cached);
					assertEquals(what, 0, plain.getOperatorsReused());
					assertTrue(what, cached.getOperatorsReused() > 0);
					assertTrue(what + ": " + cached.getOperatorsScored() + " vs " + plain.getOperatorsScored(),
							cached.getOperatorsScored() < plain.getOperatorsScored());
				}
			}
		}
	}

	/** Constraints and parent limits only filter operators, so the cache keeps them too. */
	@Test
	public void cachingKeepsConstraintsAndParentLimits() {
		DecomposableScore score = bic(asia, 5000, 7);
		StructureConstraints knowledge = new StructureConstraints();
		knowledge.require("S", "L");
		knowledge.forbid("B", "D");
		GreedyEquivalenceSearch.Result plain = new GreedyEquivalenceSearch(score).setConstraints(knowledge)
				.setMaxParents(1).setOperatorCaching(false).search();
		GreedyEquivalenceSearch.Result cached = new GreedyEquivalenceSearch(score).setConstraints(knowledge)
				.setMaxParents(1).search();
		assertSameSearch("constrained", plain, cached);
		assertEquals(plain.getOrientedByConstraints(), cached.getOrientedByConstraints());
	}

	// ------------------------------------------------------------------ turning phase

	/**
	 * Alarm, 200 rows, seed 3: Chickering's two phases stop with a compelled arc pointing the wrong
	 * way for the data; one Turn reverses it and raises the score (measured: -2510.861 to -2508.617).
	 */
	@Test
	public void turningEscapesWhereTwoPhasesStop() {
		DecomposableScore score = bic(alarm, 200, 3);
		GreedyEquivalenceSearch.Result classic = new GreedyEquivalenceSearch(score).setTurning(false).search();
		GreedyEquivalenceSearch.Result turned = new GreedyEquivalenceSearch(score).search();
		assertEquals(0, classic.getTurns());
		assertEquals(1, classic.getRounds());
		assertTrue("turns " + turned.getTurns(), turned.getTurns() >= 1);
		assertTrue(turned.getScore() + " vs " + classic.getScore(),
				turned.getScore() > classic.getScore() + GreedyEquivalenceSearch.MIN_GAIN);
		assertTrue(turned.getCpdag().toDag().isConsistent());
	}

	/**
	 * The turning phase never ends below the two phases, every step raises the score, and the trace
	 * has one entry per step; the last round makes no step.
	 */
	@Test
	public void turningNeverLowersTheScore() {
		for (SampledNetwork network : new SampledNetwork[] { asia, alarm }) {
			for (int rows : new int[] { 200, 1000 }) {
				for (long seed = 1; seed <= 4; seed++) {
					String what = network.names.size() + " variables, " + rows + " rows, seed " + seed;
					DecomposableScore score = bic(network, rows, seed);
					GreedyEquivalenceSearch.Result classic = new GreedyEquivalenceSearch(score).setTurning(false).search();
					GreedyEquivalenceSearch.Result turned = new GreedyEquivalenceSearch(score).search();
					assertTrue(what, turned.getScore() >= classic.getScore() - 1e-9);
					double[] trace = turned.getTrace();
					assertEquals(what, turned.getInserts() + turned.getDeletes() + turned.getTurns() + 1, trace.length);
					for (int i = 1; i < trace.length; i++) {
						assertTrue(what + ", step " + i, trace[i] > trace[i - 1]);
					}
					assertTrue(what, turned.getRounds() >= 2);
				}
			}
		}
	}

	/** A Turn never reverses a required arc nor points an arc the constraints forbid. */
	@Test
	public void turningKeepsTheConstraints() {
		DecomposableScore score = bic(alarm, 200, 3);
		GreedyEquivalenceSearch.Result free = new GreedyEquivalenceSearch(score).search();
		StructureConstraints knowledge = new StructureConstraints();
		// require every compelled arc of the free result: no Turn is then possible
		for (int a = 0; a < alarm.names.size(); a++) {
			for (int b = 0; b < alarm.names.size(); b++) {
				if (free.getCpdag().isDirected(a, b)) {
					knowledge.require(alarm.names.get(a), alarm.names.get(b));
				}
			}
		}
		GreedyEquivalenceSearch.Result bound = new GreedyEquivalenceSearch(score).setConstraints(knowledge).search();
		for (String[] arc : knowledge.getRequiredArcs()) {
			assertTrue(arc[0] + " -> " + arc[1], bound.getCpdag().isDirected(arc[0], arc[1]));
		}
	}

	/** The step limit counts Turns with Inserts and Deletes. */
	@Test
	public void stepLimitCountsTurns() {
		DecomposableScore score = bic(alarm, 200, 3);
		int all = new GreedyEquivalenceSearch(score).search().getTrace().length - 1;
		GreedyEquivalenceSearch.Result limited = new GreedyEquivalenceSearch(score).setMaxSteps(all - 1).search();
		assertEquals(all - 1, limited.getInserts() + limited.getDeletes() + limited.getTurns());
	}
	/**
	 * #2449's Alarm result, pinned (learning-1.16.0's ship condition): Alarm, 200 rows, seed 3, BIC.
	 * The two phases stop at 39 edges and BIC -2510.8605; GES with its turning phase takes one Turn in two
	 * rounds, to BIC -2508.6171 with 39 edges, scoring 14,953 operators with the cache. At 1,000 rows no
	 * Turn helps: both end at BIC -10383.7624 with 45 edges. Measured on the v4.50.0 tree.
	 */
	@Test
	public void alarmResultIsPinned() {
		DecomposableScore score = bic(alarm, 200, 3);
		GreedyEquivalenceSearch.Result classic = new GreedyEquivalenceSearch(score).setTurning(false).search();
		GreedyEquivalenceSearch.Result turned = new GreedyEquivalenceSearch(score).search();
		assertEquals(-2510.8605, classic.getScore(), 1e-4);
		assertEquals(39, classic.getInserts());
		assertEquals(0, classic.getDeletes());
		assertEquals(39, classic.getCpdag().getEdges().size());
		assertEquals(-2508.6171, turned.getScore(), 1e-4);
		assertEquals(1, turned.getTurns());
		assertEquals(2, turned.getRounds());
		assertEquals(39, turned.getInserts());
		assertEquals(39, turned.getCpdag().getEdges().size());
		assertEquals(14953, turned.getOperatorsScored());

		DecomposableScore large = bic(alarm, 1000, 3);
		GreedyEquivalenceSearch.Result atThousand = new GreedyEquivalenceSearch(large).search();
		assertEquals(-10383.7624, atThousand.getScore(), 1e-4);
		assertEquals(0, atThousand.getTurns());
		assertEquals(45, atThousand.getCpdag().getEdges().size());
		assertEquals(-10383.7624, new GreedyEquivalenceSearch(large).setTurning(false).search().getScore(), 1e-4);
	}
}
