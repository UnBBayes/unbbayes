package unbbayes.prs.bn;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import unbbayes.io.NetIO;

/**
 * Tests for the buffer {@link PotentialTable#sum(int)} uses to mark removed cells (#838).
 * <p>
 * By default that buffer is one array shared by every table in the JVM, and it only grows. Before
 * #838 each call cleared the array over its whole length, so after one marginalisation of a huge
 * table every later call, however small its table, paid for the huge one: up to 228 times slower
 * per propagation on Alarm. Now each call clears only the cells of its own table. These tests
 * check that results don't change and that the cells past the current table are left alone.
 */
public class PotentialTableSumBufferTest {

	/**
	 * An addition that isn't the default operation. Since #2684 the default one sums in place and needs no buffer; every other
	 * operation (the maximum of the LPE plug-in, for example) still uses it, so these tests go through this one.
	 */
	private static final PotentialTable.ISumOperation ADDITION_THROUGH_THE_BUFFER = new PotentialTable.ISumOperation() {
		public float operate(float arg1, float arg2) {
			return arg1 + arg2;
		}
	};

	/** Number of binary variables in the large table: 2^20 cells, enough to grow the buffer. */
	private static final int LARGE_TABLE_VARIABLES = 20;

	/**
	 * Builds a node with the given name and number of states.
	 * @param name the node's name
	 * @param states how many states to give it
	 * @return the node
	 */
	private static ProbabilisticNode node(String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		return node;
	}

	/**
	 * A 3 x 3 table with values 0..8, the first variable varying fastest.
	 * @param first the first variable
	 * @param second the second variable
	 * @return the table
	 */
	private static ProbabilisticTable smallTable(ProbabilisticNode first, ProbabilisticNode second) {
		ProbabilisticTable table = new ProbabilisticTable();
		table.addVariable(first);
		table.addVariable(second);
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, i);
		}
		return table;
	}

	/**
	 * The table's live values (getValues() returns the backing array, which can be longer).
	 * @param table the table
	 * @return its first tableSize() values
	 */
	private static float[] values(ProbabilisticTable table) {
		float[] result = new float[table.tableSize()];
		for (int i = 0; i < result.length; i++) {
			result[i] = table.getValue(i);
		}
		return result;
	}

	/**
	 * Marginalises a table of 2^20 cells, which grows the shared buffer to that size and leaves
	 * removed-cell marks all over it.
	 */
	private static void marginaliseLargeTable() {
		ProbabilisticTable large = new ProbabilisticTable();
		ProbabilisticNode first = null;
		for (int i = 0; i < LARGE_TABLE_VARIABLES; i++) {
			ProbabilisticNode variable = node("L" + i, 2);
			if (first == null) {
				first = variable;
			}
			large.addVariable(variable);
		}
		large.fillTable(1f);
		large.setSumOperation(ADDITION_THROUGH_THE_BUFFER);
		// Removing the first variable marks half of the cells as removed.
		large.removeVariable(first, false);
		assertEquals(1 << (LARGE_TABLE_VARIABLES - 1), large.tableSize());
	}

	/**
	 * Summing out a variable of a small table gives the same values after a large table has used
	 * (and polluted) the shared buffer.
	 */
	@Test
	public void smallTableIsRightAfterLargeTable() {
		ProbabilisticNode a = node("A", 3);
		ProbabilisticNode b = node("B", 3);

		ProbabilisticTable before = smallTable(a, b);
		before.removeVariable(a, false);
		// Summing out A, which varies fastest: (0+1+2, 3+4+5, 6+7+8).
		float[] expected = { 3f, 12f, 21f };
		assertArrayEquals(expected, values(before), 0f);

		marginaliseLargeTable();

		ProbabilisticTable after = smallTable(a, b);
		after.removeVariable(a, false);
		assertArrayEquals(expected, values(after), 0f);

		ProbabilisticTable afterThroughTheBuffer = smallTable(a, b);
		afterThroughTheBuffer.setSumOperation(ADDITION_THROUGH_THE_BUFFER);
		afterThroughTheBuffer.removeVariable(a, false);
		assertArrayEquals(expected, values(afterThroughTheBuffer), 0f);
	}

	/**
	 * A small marginalisation leaves the shared buffer's cells past its own table untouched: the
	 * cost of a call no longer depends on the largest table summed before it. This is the
	 * behaviour #838 changed; it fails on the old code, which cleared the whole array.
	 */
	@Test
	public void smallTableDoesNotClearTheWholeSharedBuffer() {
		if (!PotentialTable.isToUseSingletonArrayOfRemovedCellInDataPT()) {
			return; // another test switched the shared buffer off; nothing to check
		}
		marginaliseLargeTable();

		ProbabilisticTable small = smallTable(node("A", 3), node("B", 3));
		small.setSumOperation(ADDITION_THROUGH_THE_BUFFER);
		int smallSize = small.tableSize();
		small.removeVariable(small.getVariableAt(0), false);

		boolean[] buffer = small.isRemovedCellInDataPT();
		assertTrue("the shared buffer should still be the large one", buffer.length > smallSize);
		boolean markLeftPastSmallTable = false;
		for (int i = smallSize; i < buffer.length && !markLeftPastSmallTable; i++) {
			markLeftPastSmallTable = buffer[i];
		}
		assertTrue("cells past the small table should not have been cleared", markLeftPastSmallTable);
	}

	/**
	 * Asia's marginals after propagation are the same before and after a large table has used the
	 * shared buffer.
	 * @throws Exception if the test network cannot be loaded or compiled
	 */
	@Test
	public void networkMarginalsAreUnchangedAfterLargeTable() throws Exception {
		File asia = new File(getClass().getResource("/testCases/asia.net").toURI());
		float[] before = marginals(asia);
		marginaliseLargeTable();
		float[] after = marginals(asia);
		assertArrayEquals(before, after, 0f);
	}

	/**
	 * Compiles a network, sets X = state 0 when the network has X, propagates, and returns the
	 * first-state marginal of every node, in the network's node order.
	 * @param netFile the .net file
	 * @return the marginals
	 * @throws Exception if the network cannot be loaded or compiled
	 */
	private static float[] marginals(File netFile) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(netFile);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		TreeVariable x = (TreeVariable) net.getNode("X");
		if (x != null) {
			x.addFinding(0);
			algorithm.propagate();
		}
		float[] result = new float[net.getNodeCount()];
		for (int i = 0; i < result.length; i++) {
			result[i] = ((TreeVariable) net.getNodeAt(i)).getMarginalAt(0);
		}
		return result;
	}
}
