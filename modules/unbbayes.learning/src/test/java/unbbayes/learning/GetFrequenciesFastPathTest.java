package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * The counts of {@link LearningToolkit#getFrequencies(LearningNode, List)} when every parent is a column of the data, the
 * path made fast for #2694: the joint parent state is the first parent's state times the later parents' state counts, plus
 * the later parents' states, and a compacted row counts its weight.
 */
public class GetFrequenciesFastPathTest {

	/** X (2 states) at column 0, A (2 states) at column 1, B (3 states) at column 2. */
	private static final int[][] ROWS = { { 0, 0, 0 }, { 1, 1, 2 }, { 0, 1, 1 }, { 1, 0, 2 }, { 0, 1, 1 } };

	private static LearningNode node(String name, int pos, int states) {
		LearningNode n = new LearningNode(name, pos);
		for (int s = 0; s < states; s++) {
			n.appendState(name + s);
		}
		return n;
	}

	private static float[][] counts(int[] weights, LearningNode x, Node... parents) {
		LearningToolkit kit = new LearningToolkit() {
		};
		kit.dataBase = ROWS;
		kit.caseNumber = ROWS.length;
		kit.compacted = weights != null;
		kit.vector = weights;
		return kit.getFrequencies(x, new ArrayList<Node>(Arrays.asList(parents)));
	}

	/** Parents [A, B]: the column of a row is a * 3 + b. */
	@Test
	public void countsByJointParentState() {
		LearningNode x = node("X", 0, 2);
		float[][] n = counts(null, x, node("A", 1, 2), node("B", 2, 3));
		assertEquals(2, n.length);
		assertEquals(6, n[0].length);
		assertArrayEquals(new float[] { 1, 0, 0, 0, 2, 0 }, n[0], 0f);	// (0,0,0) at 0; (0,1,1) twice at 4
		assertArrayEquals(new float[] { 0, 0, 1, 0, 0, 1 }, n[1], 0f);	// (1,0,2) at 2; (1,1,2) at 5
	}

	/** The order of the parents is the order of the table's columns: [B, A] gives b * 2 + a. */
	@Test
	public void theParentOrderIsTheColumnOrder() {
		LearningNode x = node("X", 0, 2);
		float[][] n = counts(null, x, node("B", 2, 3), node("A", 1, 2));
		assertArrayEquals(new float[] { 1, 0, 0, 2, 0, 0 }, n[0], 0f);	// (0,0,0) at 0; (0,1,1) at 1*2+1 = 3
		assertArrayEquals(new float[] { 0, 0, 0, 0, 1, 1 }, n[1], 0f);	// (1,0,2) at 4; (1,1,2) at 5
	}

	/** A compacted row counts its weight. */
	@Test
	public void aCompactedRowCountsItsWeight() {
		LearningNode x = node("X", 0, 2);
		float[][] n = counts(new int[] { 3, 1, 2, 5, 4 }, x, node("A", 1, 2), node("B", 2, 3));
		assertArrayEquals(new float[] { 3, 0, 0, 0, 6, 0 }, n[0], 0f);
		assertArrayEquals(new float[] { 0, 0, 5, 0, 0, 1 }, n[1], 0f);
	}

	/** No parents: one column, the count of each state. */
	@Test
	public void noParents() {
		float[][] n = counts(null, node("X", 0, 2));
		assertArrayEquals(new float[] { 3 }, n[0], 0f);
		assertArrayEquals(new float[] { 2 }, n[1], 0f);
	}
}
