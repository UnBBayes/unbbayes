package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.Test;

import unbbayes.learning.score.AicScore;
import unbbayes.learning.score.BDeuScore;
import unbbayes.learning.score.BayesianDirichletScore;
import unbbayes.learning.score.BicScore;
import unbbayes.learning.score.DataScore;
import unbbayes.learning.score.DecomposableScore;
import unbbayes.learning.score.DiscreteData;
import unbbayes.learning.score.K2Score;
import unbbayes.learning.score.LocalScore;
import unbbayes.learning.score.Scores;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The scores of issue #829: BIC, AIC, BDeu and K2 against values computed by hand on a tiny data
 * set, against the old base-10 metrics of {@link ScoringToolkit} on data sampled from Asia, and the
 * family cache.
 */
public class ScoresTest {

	private static final double EPSILON = 1e-10;

	/**
	 * Six cases of two binary variables X and Y:
	 * (0,0) (0,0) (0,1) (1,1) (1,1) (1,1).
	 * X: 3 zeros, 3 ones. Y given X=0: 2 zeros, 1 one; given X=1: 0 zeros, 3 ones.
	 * Y: 2 zeros, 4 ones. X given Y=0: 2 zeros, 0 ones; given Y=1: 1 zero, 3 ones.
	 */
	private static DiscreteData tiny() {
		int[][] rows = { { 0, 0 }, { 0, 0 }, { 0, 1 }, { 1, 1 }, { 1, 1 }, { 1, 1 } };
		return new DiscreteData(new String[] { "X", "Y" }, new int[] { 2, 2 }, rows, null);
	}

	private static final int X = 0;
	private static final int Y = 1;
	private static final int[] NONE = {};

	// ---------------------------------------------------------------- hand-computed values

	@Test
	public void countsFollowTheFirstParentSlowest() {
		double[][] counts = tiny().counts(Y, new int[] { X });
		assertEquals(2, counts[0][0], 0);
		assertEquals(1, counts[0][1], 0);
		assertEquals(0, counts[1][0], 0);
		assertEquals(3, counts[1][1], 0);
	}

	@Test
	public void bicMatchesHandComputedValues() {
		DecomposableScore bic = new DataScore(tiny(), new BicScore());
		// log-likelihood minus (ln 6) / 2 per free parameter
		double x = 6 * Math.log(0.5) - 0.5 * Math.log(6);
		double yGivenX = 2 * Math.log(2.0 / 3) + Math.log(1.0 / 3) - 2 * 0.5 * Math.log(6);
		assertEquals(x, bic.familyScore(X, NONE), EPSILON);
		assertEquals(yGivenX, bic.familyScore(Y, new int[] { X }), EPSILON);
		assertEquals(x + yGivenX, bic.score(new int[][] { NONE, { X } }), EPSILON);
	}

	@Test
	public void aicMatchesHandComputedValues() {
		DecomposableScore aic = new DataScore(tiny(), new AicScore());
		assertEquals(6 * Math.log(0.5) - 1, aic.familyScore(X, NONE), EPSILON);
		assertEquals(2 * Math.log(2.0 / 3) + Math.log(1.0 / 3) - 2, aic.familyScore(Y, new int[] { X }), EPSILON);
	}

	@Test
	public void k2MatchesHandComputedValues() {
		DecomposableScore k2 = new DataScore(tiny(), new K2Score());
		// (r-1)! / (N_ij + r - 1)! * prod_k N_ijk!
		assertEquals(Math.log(1.0 / 5040 * 6 * 6), k2.familyScore(X, NONE), EPSILON);
		// X=0: 1/4! * 2! * 1!; X=1: 1/4! * 0! * 3!
		assertEquals(Math.log(2.0 / 24) + Math.log(6.0 / 24), k2.familyScore(Y, new int[] { X }), EPSILON);
	}

	@Test
	public void bdeuMatchesHandComputedValues() {
		// Gamma(a + n) / Gamma(a) = a (a + 1) ... (a + n - 1)
		// ess 1, no parents: alpha_ij = 1, alpha_ijk = 1/2
		DecomposableScore bdeu = new DataScore(tiny(), new BDeuScore(1));
		double rising6From1 = 720; // 1*2*3*4*5*6
		double rising3FromHalf = 0.5 * 1.5 * 2.5;
		assertEquals(Math.log(rising3FromHalf * rising3FromHalf / rising6From1), bdeu.familyScore(X, NONE), EPSILON);
		// ess 1, parent X: alpha_ij = 1/2, alpha_ijk = 1/4; each row has 3 cases
		double row0 = (0.25 * 1.25) * 0.25 / rising3FromHalf; // Y counts 2, 1
		double row1 = (0.25 * 1.25 * 2.25) / rising3FromHalf; // Y counts 0, 3
		assertEquals(Math.log(row0) + Math.log(row1), bdeu.familyScore(Y, new int[] { X }), EPSILON);
		// ess 4, parent X: alpha_ij = 2, alpha_ijk = 1
		DecomposableScore bdeu4 = new DataScore(tiny(), Scores.parse("BDEU:4"));
		double rising3From2 = 2 * 3 * 4;
		assertEquals(Math.log(2.0 * 1 / rising3From2) + Math.log(6.0 / rising3From2),
				bdeu4.familyScore(Y, new int[] { X }), EPSILON);
	}

	@Test
	public void bicAndBdeuAreScoreEquivalentButK2IsNot() {
		int[][] xToY = { NONE, { X } };
		int[][] yToX = { { Y }, NONE };
		for (LocalScore local : new LocalScore[] { new BicScore(), new AicScore(), new BDeuScore(1), new BDeuScore(10) }) {
			DecomposableScore score = new DataScore(tiny(), local);
			assertEquals(local.getName(), score.score(xToY), score.score(yToX), EPSILON);
		}
		DecomposableScore k2 = new DataScore(tiny(), new K2Score());
		assertNotEquals(k2.score(xToY), k2.score(yToX), 1e-6);
	}

	@Test
	public void lnGammaMatchesKnownValues() {
		assertEquals(Math.log(24), BayesianDirichletScore.lnGamma(5), 1e-12);
		assertEquals(0.5 * Math.log(Math.PI), BayesianDirichletScore.lnGamma(0.5), 1e-12);
		assertEquals(0, BayesianDirichletScore.lnGamma(1), 1e-12);
	}

	// ---------------------------------------------------------------- missing values and weights

	@Test
	public void rowsWithAMissingValueAreLeftOutOnce() {
		int[][] rows = { { 0, 0 }, { -1, 1 }, { 1, -1 }, { 1, 1 } };
		DiscreteData data = DiscreteData.withCounts(new String[] { "X", "Y" }, new int[] { 2, 2 }, rows,
				new int[] { 1, 5, 7, 2 });
		assertEquals(2, data.getRowCount());
		assertEquals(2, data.getDroppedRowCount());
		// every family is counted on the same two complete rows, (0,0) once and (1,1) twice
		double[][] x = data.counts(X, NONE);
		assertEquals(1, x[0][0], 0);
		assertEquals(2, x[0][1], 0);
		double[][] y = data.counts(Y, NONE);
		assertEquals(1, y[0][0], 0);
		assertEquals(2, y[0][1], 0);
		double[][] yGivenX = data.counts(Y, new int[] { X });
		assertEquals(1, yGivenX[0][0], 0);
		assertEquals(2, yGivenX[1][1], 0);
		assertEquals(3, yGivenX[0][0] + yGivenX[0][1] + yGivenX[1][0] + yGivenX[1][1], 0);
	}

	/**
	 * The review's example (#836): Y uniform over 1,000 rows, Z independent of Y and missing in half
	 * of them. Counting each family on its own available rows scored Y | Z about 344 above Y alone, so
	 * a search added Z -> Y. On the complete rows, a useless parent must lower every score.
	 */
	@Test
	public void anOftenMissingParentDoesNotLookUseful() {
		int[][] rows = new int[1000][];
		for (int r = 0; r < rows.length; r++) {
			int y = r % 2;
			int z = (r / 4) % 2; // independent of y, balanced
			rows[r] = new int[] { y, r % 4 < 2 ? z : DiscreteData.MISSING };
		}
		DiscreteData data = new DiscreteData(new String[] { "Y", "Z" }, new int[] { 2, 2 }, rows, null);
		assertEquals(500, data.getDroppedRowCount());
		for (String name : Scores.NAMES) {
			DecomposableScore score = new DataScore(data, Scores.parse(name));
			double alone = score.familyScore(0, NONE);
			double withZ = score.familyScore(0, new int[] { 1 });
			assertTrue(name + ": " + withZ + " vs " + alone, withZ < alone);
		}
	}

	@Test
	public void weightsCountAsRepeatedRows() {
		int[][] compact = { { 0, 0 }, { 0, 1 }, { 1, 1 } };
		DiscreteData weighted = DiscreteData.withCounts(new String[] { "X", "Y" }, new int[] { 2, 2 }, compact,
				new int[] { 2, 1, 3 });
		for (String name : Scores.NAMES) {
			DecomposableScore a = new DataScore(tiny(), Scores.parse(name));
			DecomposableScore b = new DataScore(weighted, Scores.parse(name));
			assertEquals(name, a.familyScore(Y, new int[] { X }), b.familyScore(Y, new int[] { X }), EPSILON);
		}
	}

	@Test
	public void dataIsChecked() {
		try {
			new DiscreteData(new String[] { "X" }, new int[] { 2 }, new int[][] { { 2 } }, null);
			fail("state 2 of a binary variable");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("X"));
		}
		try {
			new DiscreteData(new String[] { "X" }, new int[] { 2 }, new int[][] { { -2 } }, null);
			fail("-2 is neither a state nor the missing value");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("-2"));
		}
	}

	// ---------------------------------------------------------------- names

	@Test
	public void scoresAreParsedByName() {
		assertTrue(Scores.parse("bic") instanceof BicScore);
		assertTrue(Scores.parse(" AIC ") instanceof AicScore);
		assertTrue(Scores.parse("K2") instanceof K2Score);
		assertEquals(BDeuScore.DEFAULT_EQUIVALENT_SAMPLE_SIZE,
				((BDeuScore) Scores.parse("BDEU")).getEquivalentSampleSize(), 0);
		assertEquals(10, ((BDeuScore) Scores.parse("bdeu : 10")).getEquivalentSampleSize(), 0);
		assertEquals(10, ((BDeuScore) Scores.parse(Scores.parse("BDEU:10").getName())).getEquivalentSampleSize(), 0);
		for (String bad : new String[] { "MDL", "BIC:2", "BDEU:0", "BDEU:x", "" }) {
			assertFalse(bad, Scores.isKnown(bad));
		}
	}

	// ---------------------------------------------------------------- cache

	@Test
	public void theCacheServesRepeatedFamiliesInAnyParentOrder() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] rows = KnownNetworks.sample(asia, 500, 829L);
		DataScore score = new DataScore(data(asia, rows), new BicScore());
		double first = score.familyScore(7, new int[] { 2, 5 });
		assertEquals(0, score.getCacheHits());
		assertEquals(1, score.getCacheMisses());
		assertEquals(first, score.familyScore(7, new int[] { 5, 2 }), 0);
		assertEquals(1, score.getCacheHits());
		assertEquals(1, score.getCacheSize());
		score.clearCache();
		assertEquals(0, score.getCacheSize());
	}

	// ---------------------------------------------------------------- old metrics

	/**
	 * MDL is BIC, GH is K2 and BDEU is BDeu, in base-10 logarithms; the new scores are natural
	 * logarithms. Checked on families of Asia, through the old toolkit's counting.
	 */
	@Test
	public void newScoresAreTheOldMetricsInNaturalLogarithms() throws Exception {
		ProbabilisticNetwork asia = KnownNetworks.load("asia");
		int[][] rows = KnownNetworks.sample(asia, 2000, 829L);
		List<Node> variables = KnownNetworks.learningVariables(asia);
		DiscreteData data = data(asia, rows);
		String[][] pairs = { { "MDL", "BIC" }, { "GH", "K2" }, { "BDEU", "BDEU" }, { "BDEU:10", "BDEU:10" } };
		int[][] parentSets = { {}, { 1 }, { 1, 3 }, { 0, 2, 4 } };
		for (String[] pair : pairs) {
			LocalSearchToolkit.ToolkitScore old = new LocalSearchToolkit.ToolkitScore(variables, rows, null,
					rows.length, pair[0], false);
			DataScore modern = new DataScore(data, Scores.parse(pair[1]));
			for (int[] parents : parentSets) {
				int child = 7;
				double expected = old.familyScore(child, parents) * Math.log(10);
				assertEquals(pair[0] + " vs " + pair[1], expected, modern.familyScore(child, parents),
						1e-6 * Math.abs(expected));
			}
		}
		// the new metric names of the toolkit give the new scores
		for (String name : new String[] { "BIC", "AIC", "K2" }) {
			LocalSearchToolkit.ToolkitScore viaToolkit = new LocalSearchToolkit.ToolkitScore(variables, rows, null,
					rows.length, name, false);
			DataScore modern = new DataScore(data, Scores.parse(name));
			assertEquals(name, modern.familyScore(5, new int[] { 1, 3 }), viaToolkit.familyScore(5, new int[] { 1, 3 }),
					1e-6 * Math.abs(modern.familyScore(5, new int[] { 1, 3 })));
		}
	}

	/** @return the sampled rows as {@link DiscreteData}, with the network's names and states. */
	static DiscreteData data(ProbabilisticNetwork net, int[][] rows) {
		String[] names = KnownNetworks.columns(net);
		int[] arities = new int[names.length];
		for (int i = 0; i < names.length; i++) {
			arities[i] = net.getNodeAt(i).getStatesSize();
		}
		return new DiscreteData(names, arities, rows, null);
	}
}
