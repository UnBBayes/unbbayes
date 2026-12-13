package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * The B algorithm picks the best arc from its gain matrix ({@link BToolkit#maxMatrix()}). Gains
 * that tie up to floating-point noise must give the same arc on every platform (issue #779).
 */
public class BToolkitTieBreakTest {

	/** A BToolkit over {@code n} variables with the given gain matrix. */
	private static BToolkit toolkit(double[][] gains) {
		BToolkit kit = new BToolkit() {
		};
		List<Node> variables = new ArrayList<Node>();
		for (int i = 0; i < gains.length; i++) {
			variables.add(new LearningNode("V" + i, i));
		}
		kit.variablesVector = variables;
		kit.gMatrix = gains;
		return kit;
	}

	private static final double NEG = Double.NEGATIVE_INFINITY;

	/** The Mac values of the first B+MDL step on Chest_Clinic: an arc and its reverse, one ulp apart. */
	@Test
	public void oneUlpApartIsATieBrokenByColumnOrder() {
		double a = 101.10903737548071;
		double b = 101.1090373754806; // the reverse arc, a few ulps lower on macOS
		// child 0 <- parent 1 (backward) has the larger value; child 1 <- parent 0 (forward) wins anyway
		assertArrayEquals(new int[] { 1, 0 }, toolkit(new double[][] { { NEG, a }, { b, NEG } }).maxMatrix());
		// and the same arc wins when the noise goes the other way (as on Linux)
		assertArrayEquals(new int[] { 1, 0 }, toolkit(new double[][] { { NEG, b }, { a, NEG } }).maxMatrix());
	}

	@Test
	public void clearWinnerIsPickedWhateverItsDirection() {
		// backward arc 0 <- 2 is clearly best
		double[][] gains = { { NEG, 1.0, 5.0 }, { 1.0, NEG, 2.0 }, { 4.0, 2.0, NEG } };
		assertArrayEquals(new int[] { 0, 2 }, toolkit(gains).maxMatrix());
	}

	@Test
	public void exactTieBetweenParentsPrefersForwardArcThenLowerIndices() {
		// child 2 gains the same from parent 1 (forward) and parent 3 (backward)
		double[][] gains = { { NEG, 0, 0, 0 }, { 0, NEG, 0, 0 }, { 0, 0.5, NEG, 0.5 }, { 0, 0, 0, NEG } };
		assertArrayEquals(new int[] { 2, 1 }, toolkit(gains).maxMatrix());
		// two forward arcs with the same gain: the lower child, then the lower parent
		double[][] forward = { { NEG, 0, 0 }, { 0.5, NEG, 0 }, { 0.5, 0.5, NEG } };
		assertArrayEquals(new int[] { 1, 0 }, toolkit(forward).maxMatrix());
	}

	/**
	 * A chain of near-ties must not drift the reference down (issue #1388): the forward arc that wins
	 * the tie is slightly below the best gain, and a later backward arc that only ties with the best
	 * gain must not then win outright.
	 */
	@Test
	public void nearTieChainKeepsTheLargestGainAsReference() {
		double best = 100.0;
		double tol = BToolkit.TIE_TOLERANCE * best;
		double[][] gains = { { NEG, best, 0, 0 }, // 0 <- 1: backward, the largest gain
				{ best - 0.9 * tol, NEG, 0, 0 }, // 1 <- 0: forward, ties with it and wins the tie
				{ 0, 0, NEG, best + 0.5 * tol }, // 2 <- 3: backward, ties with the largest gain only
				{ 0, 0, 0, NEG } };
		assertArrayEquals(new int[] { 1, 0 }, toolkit(gains).maxMatrix());
	}

	@Test
	public void noPositiveGainStillReturnsACell() {
		// B stops when the best gain is not positive, so any cell will do, as long as it is a cell
		double[][] gains = { { NEG, NEG }, { NEG, NEG } };
		int[] best = toolkit(gains).maxMatrix();
		assertTrue(gains[best[0]][best[1]] == NEG);
	}

	@Test
	public void tieToleranceIsRelativeAndIgnoresRealDifferences() {
		assertTrue(BToolkit.isTie(101.10903737548071, 101.1090373754806));
		assertTrue(BToolkit.isTie(0.0, 1e-12));
		assertFalse(BToolkit.isTie(17.16, 17.17));
		assertFalse(BToolkit.isTie(NEG, 0.0));
		assertTrue(BToolkit.isTie(NEG, NEG));
	}
}
