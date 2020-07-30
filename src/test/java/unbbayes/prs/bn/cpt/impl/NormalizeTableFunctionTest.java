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

}
