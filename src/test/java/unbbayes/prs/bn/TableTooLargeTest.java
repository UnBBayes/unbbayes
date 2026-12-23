package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * #2194: a table above 2^31 cells gives a named error, not a NegativeArraySizeException, and nothing is allocated.
 */
public class TableTooLargeTest {

	/** A node with the given number of states (names are cheap strings). */
	private static ProbabilisticNode node(String name, int states) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		for (int i = 0; i < states; i++) {
			n.appendState("s" + i);
		}
		return n;
	}

	@Test
	public void checkedTableSizeAcceptsTheLargestArray() {
		assertEquals(Integer.MAX_VALUE, PotentialTable.checkedTableSize(Integer.MAX_VALUE));
		assertEquals(0, PotentialTable.checkedTableSize(0));
	}

	@Test
	public void checkedTableSizeNamesTheSize() {
		long cells = 3L * Integer.MAX_VALUE;
		try {
			PotentialTable.checkedTableSize(cells);
			fail("expected TableTooLargeException");
		} catch (TableTooLargeException e) {
			assertEquals(cells, e.getCells());
			assertTrue(e.getMessage(), e.getMessage().contains("clique of " + cells + " cells exceeds the 2^31 table limit"));
		}
	}

	@Test
	public void addVariableRefusesBeforeAllocating() {
		// 50000 x 50000 = 2.5e9 cells: the int product is negative (-1794967296)
		PotentialTable table = new ProbabilisticTable();
		table.addVariable(node("A", 50000));
		float[] before = table.getValues();
		try {
			table.addVariable(node("B", 50000));
			fail("expected TableTooLargeException");
		} catch (TableTooLargeException e) {
			assertEquals(2500000000L, e.getCells());
		}
		// the table is unchanged: same array, same size, still one variable
		assertTrue(before == table.getValues());
		assertEquals(50000, table.tableSize());
		assertEquals(1, table.variableCount());
	}
}
