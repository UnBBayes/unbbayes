package unbbayes.learning.search;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.learning.score.DecomposableScore;

/**
 * Searches break near-ties in a fixed order (#883): two moves whose gains differ only by
 * floating-point noise give the same network whichever way the noise goes.
 */
public class TieBreakingTest {

	/**
	 * Two variables; either arc gains 1, and the arc B -> A also gets {@code noise}, as a
	 * score-equivalent score's rounding would give it.
	 */
	private static DecomposableScore twoVariables(final double noise) {
		return new DecomposableScore() {
			public int getVariableCount() {
				return 2;
			}

			public String getVariableName(int variable) {
				return variable == 0 ? "A" : "B";
			}

			public double familyScore(int child, int[] parents) {
				if (parents.length == 0) {
					return 0;
				}
				return child == 0 ? 1 + noise : 1;
			}

			public String getName() {
				return "noisy";
			}
		};
	}

	@Test
	public void noiseDoesNotChooseTheArc() {
		for (int run = 0; run < 2; run++) {
			int[][][] found = new int[3][][];
			double[] noises = { -1e-12, 0, 1e-12 };
			for (int i = 0; i < noises.length; i++) {
				LocalSearch<?> search = run == 0 ? new HillClimbingSearch(twoVariables(noises[i]))
						: new TabuSearch(twoVariables(noises[i]));
				found[i] = search.search().getParents();
			}
			assertArrayEquals(found[1], found[0]);
			assertArrayEquals(found[1], found[2]);
			// one arc, either way round
			assertTrue(found[1][0].length + found[1][1].length == 1);
		}
	}

	@Test
	public void clearlyBetterNeedsMoreThanTheTolerance() {
		assertTrue(LocalSearch.clearlyBetter(1 + 2 * LocalSearch.MIN_GAIN, 1));
		assertFalse(LocalSearch.clearlyBetter(1 + 1e-12, 1));
		assertFalse(LocalSearch.clearlyBetter(1, 1));
		assertFalse(LocalSearch.clearlyBetter(1 - 1e-12, 1));
	}
}
