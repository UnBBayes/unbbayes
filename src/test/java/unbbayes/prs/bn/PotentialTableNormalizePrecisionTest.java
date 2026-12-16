package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Precision of {@link PotentialTable#normalize()} and {@link PotentialTable#getSum()} on large tables
 * (#847).
 * <p>
 * Both used to add every cell into a float running sum. Once that sum is near 1, a float can only
 * step by about 6e-8, so each small cell is rounded as it is added, always in the same direction
 * when the cells are alike. On a clique of millions of cells the normalising constant came out
 * wrong, and every marginal read from the clique was off by the same factor: the performance study
 * (#807) measured marginals 0.034 away from an all-double reference on a network of 10^8 clique
 * cells. The sums are now accumulated in double; the cells stay float.
 */
public class PotentialTableNormalizePrecisionTest {

	/** 2^20 cells: large enough for the float rounding to add up, small enough for a unit test. */
	private static final int VARIABLES = 20;

	/** The first cell; the other cells share 1 - BIG equally. */
	private static final float BIG = 0.9f;

	/**
	 * A table of 2^20 cells whose first cell is 0.9 and whose other cells share 0.1 equally (about
	 * 9.5e-8 each, 1.6 float steps of a sum near 0.9): its exact sum is 1 within float rounding of
	 * the cells themselves.
	 */
	private static ProbabilisticTable largeTable() {
		ProbabilisticTable table = new ProbabilisticTable();
		for (int i = 0; i < VARIABLES; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("V" + i);
			node.appendState("s0");
			node.appendState("s1");
			table.addVariable(node);
		}
		int size = table.tableSize();
		float small = (1f - BIG) / (size - 1);
		table.setValue(0, BIG);
		for (int i = 1; i < size; i++) {
			table.setValue(i, small);
		}
		return table;
	}

	/** The exact (double) sum of a table's cells. */
	private static double exactSum(PotentialTable table) {
		double sum = 0;
		for (int i = 0; i < table.tableSize(); i++) {
			sum += table.getValue(i);
		}
		return sum;
	}

	/**
	 * normalize() returns the true sum and leaves a table that sums to 1, with its large cell
	 * unchanged. Fails on the old code: its float sum came out about 1.025, so the cells were
	 * divided by it and summed to about 0.975.
	 */
	@Test
	public void normalizeKeepsTheSumOfALargeTable() {
		ProbabilisticTable table = largeTable();
		double before = exactSum(table);
		assertEquals("the test table should already sum to 1", 1.0, before, 1e-5);

		float factor = table.normalize();

		assertEquals("normalising constant", before, factor, 1e-5);
		assertEquals("sum after normalize()", 1.0, exactSum(table), 1e-5);
		assertEquals("the large cell", BIG, table.getValue(0), 1e-5);
	}

	/**
	 * normalize() still rescales a large table that does not sum to 1, and its result sums to 1.
	 */
	@Test
	public void normalizeRescalesALargeTable() {
		ProbabilisticTable table = largeTable();
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, table.getValue(i) * 4f); // powers of 2 are exact
		}
		float factor = table.normalize();
		assertEquals(4.0, factor, 4e-5);
		assertEquals(1.0, exactSum(table), 1e-5);
		assertEquals(BIG, table.getValue(0), 1e-5);
	}

	/** getSum() returns the true sum of a large table. Fails on the old code (about 1.025). */
	@Test
	public void getSumOfALargeTable() {
		ProbabilisticTable table = largeTable();
		assertEquals(exactSum(table), table.getSum(), 1e-5);
	}

	/** Small tables give the same results as before: a CPT column normalised to 1. */
	@Test
	public void normalizeSmallTable() {
		ProbabilisticTable table = new ProbabilisticTable();
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("a0");
		node.appendState("a1");
		node.appendState("a2");
		table.addVariable(node);
		table.setValue(0, 1f);
		table.setValue(1, 2f);
		table.setValue(2, 5f);
		assertEquals(8f, table.normalize(), 0f);
		assertEquals(0.125f, table.getValue(0), 0f);
		assertEquals(0.25f, table.getValue(1), 0f);
		assertEquals(0.625f, table.getValue(2), 0f);
	}

	/**
	 * A two-cell table with the given cells.
	 */
	private static ProbabilisticTable twoCells(float first, float second) {
		ProbabilisticTable table = new ProbabilisticTable();
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("X");
		node.appendState("s0");
		node.appendState("s1");
		table.addVariable(node);
		table.setValue(0, first);
		table.setValue(1, second);
		return table;
	}

	/**
	 * A sum slightly below 1 (here 0.99996, inside the old tolerance of 5e-5) is rescaled to 1 and the factor is
	 * returned (#2091). Fails on the old code, which left the table summing to 0.99996.
	 */
	@Test
	public void normalizeRescalesASumJustBelowOne() {
		ProbabilisticTable table = twoCells(0.5f, 0.49996f);

		float factor = table.normalize();

		assertEquals("normalising constant", 0.99996, factor, 1e-7);
		assertEquals("sum after normalize()", 1.0, exactSum(table), 1e-7);
		assertEquals("the cells keep their ratio", 0.5 / 0.49996, table.getValue(0) / (double) table.getValue(1), 1e-6);
	}

	/** The same for a sum slightly above 1 (1.00004). Fails on the old code. */
	@Test
	public void normalizeRescalesASumJustAboveOne() {
		ProbabilisticTable table = twoCells(0.5f, 0.50004f);

		float factor = table.normalize();

		assertEquals("normalising constant", 1.00004, factor, 1e-7);
		assertEquals("sum after normalize()", 1.0, exactSum(table), 1e-7);
	}

	/** A table whose sum is within float rounding noise of 1 (1e-7 here) is left as it is, cell for cell: dividing by
	 * it would only add rounding noise (#2091); an exactly normalised table keeps its factor of 1. */
	@Test
	public void normalizeLeavesAnExactlyNormalisedTableAlone() {
		ProbabilisticTable table = twoCells(0.25f, 0.75f);

		assertEquals(1f, table.normalize(), 0f);
		assertEquals(0.25f, table.getValue(0), 0f);
		assertEquals(0.75f, table.getValue(1), 0f);

		ProbabilisticTable noisy = twoCells(0.5f, 0.5000001f);
		noisy.normalize();
		assertEquals(0.5f, noisy.getValue(0), 0f);
		assertEquals(0.5000001f, noisy.getValue(1), 0f);
	}
}
