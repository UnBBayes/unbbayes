package unbbayes.prs.bn.cpt.impl;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

public class FillUniformTableFunctionTest {

	/** Fills the table of a three-state node without parents and compares the column. */
	private static void check(float[] column, float[] expected) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.appendState("a");
		node.appendState("b");
		node.appendState("c");
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		for (int i = 0; i < column.length; i++) {
			table.setValue(i, column[i]);
		}

		new FillUniformTableFunction().applyFunction(table);

		for (int i = 0; i < expected.length; i++) {
			assertEquals("state " + i, expected[i], table.getValue(i), 0f);
		}
	}

	@Test
	public void columnAboveOneIsLeftAlone() {
		check(new float[] { 0.9f, 0.3f, 0f }, new float[] { 0.9f, 0.3f, 0f });
	}

	@Test
	public void columnThatAddsUpToOneIsLeftAlone() {
		// as floats these add up to slightly more than 1
		check(new float[] { 0.6f, 0.4f, 0f }, new float[] { 0.6f, 0.4f, 0f });
		// and these to about 2.2e-8 less than 1, which is within the tolerance
		check(new float[] { 0.9f, 0.1f, 0f }, new float[] { 0.9f, 0.1f, 0f });
	}

	@Test
	public void whatIsLeftIsSharedAmongTheZeros() {
		check(new float[] { 0.5f, 0f, 0f }, new float[] { 0.5f, 0.25f, 0.25f });
	}
}
