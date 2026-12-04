package unbbayes.learning;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.bn.LearningNode;

/**
 * EM for missing data must iterate until every state's probability is stable, not only the last
 * state's (LEARN-05, issue #363).
 */
public class LearningToolkitEMTest {

	private static LearningNode node(int states) {
		LearningNode node = new LearningNode("X", 0);
		for (int s = 0; s < states; s++) {
			node.appendState("s" + s);
		}
		return node;
	}

	/**
	 * The fixed point of the update soma_j = n_j + M (1 + soma_j) / (r + N), where N = sum of the
	 * complete and missing counts and M = sum of the missing counts.
	 */
	private static double fixedPoint(float complete, float totalMissing, double denominator) {
		double share = totalMissing / denominator;
		return (complete + share) / (1 - share);
	}

	private static float[][] run(float[] complete, float[] missing) {
		float[][] nijk = new float[complete.length][1];
		float[][] nijkMissing = new float[complete.length][1];
		for (int j = 0; j < complete.length; j++) {
			nijk[j][0] = complete[j];
			nijkMissing[j][0] = missing[j];
		}
		LearningToolkit toolkit = new LearningToolkit() {
		};
		return toolkit.getProbability(nijkMissing, nijk, node(complete.length));
	}

	private static void assertConverged(float[] complete, float[] missing, float[][] result) {
		float totalMissing = 0;
		float total = 0;
		for (int j = 0; j < complete.length; j++) {
			totalMissing += missing[j];
			total += complete[j] + missing[j];
		}
		for (int j = 0; j < complete.length; j++) {
			double expected = fixedPoint(complete[j], totalMissing, complete.length + total);
			assertEquals("state " + j, expected, result[j][0], 2.0);
		}
	}

	@Test
	public void testLastStateStableFromTheStart() {
		// the last state's probability starts at its fixed point (1/3), so the old check stopped
		// after one iteration with state 0 at 58 instead of about 6
		float[] complete = { 0, 20, 10 };
		float m = 200f / 3;
		float[] missing = { m, m, m };
		assertConverged(complete, missing, run(complete, missing));
	}

	@Test
	public void testConvergesForSeveralCountPatterns() {
		float[][] completes = { { 50, 5 }, { 0, 0, 100 }, { 3, 30, 300, 0 }, { 10, 10, 10 } };
		for (float[] complete : completes) {
			float[] missing = new float[complete.length];
			java.util.Arrays.fill(missing, 120f / complete.length);
			assertConverged(complete, missing, run(complete, missing));
		}
	}
}
