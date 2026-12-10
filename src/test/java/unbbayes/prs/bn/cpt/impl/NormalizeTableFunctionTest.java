package unbbayes.prs.bn.cpt.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

public class NormalizeTableFunctionTest {

	private static boolean backup;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		backup = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(backup);
	}

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	public void applyFunctionOld(PotentialTable table) {
		float[] totalSum = new float[table.tableSize()];
		float value;
		int[] coord = new int[table.variableCount()];
		for (int i = 0; i < table.tableSize(); i++) {
			value = table.getValue(i);
			coord = table.getMultidimensionalCoord(i);
			coord[0] = 0;
			totalSum[table.getLinearCoord(coord)] += value;
		}

		for (int i = 0; i < table.tableSize(); i++) {
			coord = table.getMultidimensionalCoord(i);
			coord[0] = 0;
			if (totalSum[table.getLinearCoord(coord)] == 0.0) {
				// all values in the column was equal and was zero. Consider
				// uniform in this case
				value = 1f / table.getVariableAt(0).getStatesSize();
			} else {
				value = table.getValue(i)
						/ totalSum[table.getLinearCoord(coord)];
			}
			table.setValue(i, value);
		}
	}

	/**
	 * Compares {@link NormalizeTableFunction#applyFunction(PotentialTable)}
	 * against {@link #applyFunctionOld(PotentialTable)}.
	 */
	@Test
	public void testApplyFunction() {
		long seed = System.currentTimeMillis();
		System.out.println("Seed = " + seed);
		Random rand = new Random(seed);

		// the CPTs to test
		PotentialTable table = (PotentialTable) ProbabilisticTableFactory
				.getInstance().getProbabilityFunction();
		PotentialTable baseline = (PotentialTable) ProbabilisticTableFactory
				.getInstance().getProbabilityFunction();

		// add random nodes to CPT
		int numNodes = 10;
		for (int nodeIndex = 0; nodeIndex < numNodes; nodeIndex++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("Node" + nodeIndex);
			int numStates = 1 + rand.nextInt(7);
			for (int state = 0; state < numStates; state++) {
				node.appendState("state" + state);
			}
			table.addVariable(node);
			baseline.addVariable(node);
		}

		assertTrue(table.tableSize() > 0);
		assertEquals(numNodes, table.getVariablesSize());
		int productSpace = 1;
		for (int varIndex = 0; varIndex < table
				.getVariablesSize(); varIndex++) {
			productSpace *= table.getVariableAt(varIndex).getStatesSize();
		}
		assertEquals(productSpace, table.tableSize());
		assertEquals(table.tableSize(), baseline.tableSize());

		// add random numbers to cells in CPT
		for (int cell = 0; cell < table.tableSize(); cell++) {
			float value = rand.nextFloat();
			table.setValue(cell, value);
			baseline.setValue(cell, value);
		}

		// the object to test
		NormalizeTableFunction function = new NormalizeTableFunction();

		// run the baseline
		this.applyFunctionOld(baseline);

		// run the function to test
		function.applyFunction(table);

		// compare them
		assertEquals(baseline.tableSize(), table.tableSize());
		for (int cell = 0; cell < baseline.tableSize(); cell++) {
			assertEquals("Cell = " + cell, baseline.getValue(cell),
					table.getValue(cell), 0.00005f);
		}
	}

	/** A table with one variable of the given states, holding {@code values}. */
	private static PotentialTable table(float... values) {
		PotentialTable ret = (PotentialTable) ProbabilisticTableFactory.getInstance().getProbabilityFunction();
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("D");
		for (int state = 0; state < values.length; state++) {
			node.appendState("s" + state);
		}
		ret.addVariable(node);
		for (int cell = 0; cell < values.length; cell++) {
			ret.setValue(cell, values[cell]);
		}
		return ret;
	}

	/**
	 * A column that is already a distribution is left bit for bit as it is (#863): 0.39 + 0.41 +
	 * 0.2 sums to 0.99999994f, and dividing by that used to turn 0.39 into 0.39000002.
	 */
	@Test
	public void leavesADistributionExactlyAsItIs() {
		float[][] columns = { { 0.39f, 0.41f, 0.2f }, { 0.1f, 0.2f, 0.7f }, { 0.01f, 0.99f },
				{ 0.05f, 0.15f, 0.25f, 0.35f, 0.2f }, { 1f / 3, 1f / 3, 1f / 3 }, { 0.3f, 0.7f } };
		NormalizeTableFunction function = new NormalizeTableFunction(true);
		for (float[] column : columns) {
			PotentialTable table = table(column);
			for (int round = 0; round < 3; round++) {
				function.applyFunction(table);
			}
			for (int cell = 0; cell < column.length; cell++) {
				assertEquals(java.util.Arrays.toString(column) + " cell " + cell,
						Float.floatToIntBits(column[cell]), Float.floatToIntBits(table.getValue(cell)));
			}
		}
	}

	/** A column that does not sum to 1 is still normalized, and a column of zeros made uniform. */
	@Test
	public void stillNormalizesOtherColumns() {
		NormalizeTableFunction function = new NormalizeTableFunction(true);
		PotentialTable table = table(0.3f, 0.3f);
		function.applyFunction(table);
		assertEquals(0.5f, table.getValue(0), 0f);
		assertEquals(0.5f, table.getValue(1), 0f);
		table = table(2f, 6f);
		function.applyFunction(table);
		assertEquals(0.25f, table.getValue(0), 1e-7f);
		assertEquals(0.75f, table.getValue(1), 1e-7f);
		table = table(0f, 0f, 0f, 0f);
		function.applyFunction(table);
		for (int cell = 0; cell < 4; cell++) {
			assertEquals(0.25f, table.getValue(cell), 0f);
		}
		// off by more than rounding: normalized
		table = table(0.5f, 0.5001f);
		function.applyFunction(table);
		assertEquals(1f, table.getValue(0) + table.getValue(1), 1e-6f);
		assertTrue(table.getValue(0) != 0.5f);
	}

	/**
	 * The default (no opt-in) is unchanged: a column within rounding of 1 is still divided by its
	 * float sum, so the ~25 other callers keep their results bit for bit (#863 review).
	 */
	@Test
	public void defaultStillDividesANearlyNormalizedColumn() {
		PotentialTable table = table(0.39f, 0.41f, 0.2f);
		float sum = 0.39f + 0.41f + 0.2f;
		new NormalizeTableFunction().applyFunction(table);
		assertEquals(Float.floatToIntBits(0.39f / sum), Float.floatToIntBits(table.getValue(0)));
		assertTrue(table.getValue(0) != 0.39f);
	}
}
