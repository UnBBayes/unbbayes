package unbbayes.learning;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Counts with missing values: a compacted row (one row plus a repetition count) must weigh as much
 * as the same row repeated (LEARN-04, issue #362).
 */
public class LearningToolkitMissingDataTest {

	private static final int MISSING = -1;

	/** Rows of (A, B); B is missing in some of them. */
	private static final int[][] ROWS = { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 0, MISSING }, { 1, MISSING },
			{ MISSING, 0 } };
	/** How many times each row occurs. */
	private static final int[] REPEAT = { 30, 10, 20, 15, 5, 8 };

	private static LearningNode node(String name, int pos) {
		LearningNode node = new LearningNode(name, pos);
		node.appendState("s0");
		node.appendState("s1");
		return node;
	}

	private static LearningToolkit toolkit(int[][] data, int[] vector, boolean compacted) {
		LearningToolkit toolkit = new LearningToolkit() {
		};
		toolkit.dataBase = data;
		toolkit.vector = vector;
		toolkit.compacted = compacted;
		toolkit.caseNumber = data.length;
		return toolkit;
	}

	private static int[][] expanded() {
		List<int[]> rows = new ArrayList<int[]>();
		for (int r = 0; r < ROWS.length; r++) {
			for (int i = 0; i < REPEAT[r]; i++) {
				rows.add(ROWS[r].clone());
			}
		}
		return rows.toArray(new int[rows.size()][]);
	}

	private static void assertSameCounts(float[][] expected, float[][] actual) {
		assertEquals(expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertArrayEquals("row " + i, expected[i], actual[i], 1e-2f);
		}
	}

	private static float total(float[][] counts) {
		float total = 0;
		for (float[] row : counts) {
			for (float value : row) {
				total += value;
			}
		}
		return total;
	}

	@Test
	public void testCompactedDataCountsLikeExpandedDataWithParent() {
		LearningNode a = node("A", 0);
		LearningNode b = node("B", 1);
		List<Node> parents = Collections.<Node>singletonList(a);

		float[][] fromExpanded = toolkit(expanded(), null, false).getFrequencies(b, parents);
		float[][] fromCompacted = toolkit(ROWS, REPEAT, true).getFrequencies(b, parents);

		assertSameCounts(fromExpanded, fromCompacted);
	}

	@Test
	public void testCompactedDataCountsLikeExpandedDataWithoutParent() {
		LearningNode b = node("B", 1);

		float[][] fromExpanded = toolkit(expanded(), null, false).getFrequencies(b, null);
		float[][] fromCompacted = toolkit(ROWS, REPEAT, true).getFrequencies(b, null);

		assertSameCounts(fromExpanded, fromCompacted);
		// every case is counted once: 88 cases in all
		assertEquals(88f, total(fromCompacted), 1e-2f);
	}
}
