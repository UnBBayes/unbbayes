package edu.gmu.ace.scicast;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;

/**
 * Tests of {@link MarkovEngineImpl#isCliqueTableChanged(PotentialTable, PotentialTable, float)}, which decides
 * whether a trade changed a clique enough to be kept in the history of conditional probabilities (issue #824).
 */
public class CliqueTableChangeTest {

	/** The engine's default error margin for probabilities. */
	private static final float MARGIN = 0.001f;

	/**
	 * @param values : the cells of the table, in order
	 * @return a table over one node with as many states as values
	 */
	private static PotentialTable table(float... values) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("n");
		for (int i = 0; i < values.length; i++) {
			node.appendState("s" + i);
		}
		PotentialTable table = new ProbabilisticTable();
		table.addVariable(node);
		for (int i = 0; i < values.length; i++) {
			table.setValue(i, values[i]);
		}
		return table;
	}

	/**
	 * @param cells : how many cells
	 * @return a uniform distribution over that many cells
	 */
	private static float[] uniform(int cells) {
		float[] values = new float[cells];
		java.util.Arrays.fill(values, 1f / cells);
		return values;
	}

	/** Equal tables, and tables that differ only by float rounding, have not changed. */
	@Test
	public void equalTablesHaveNotChanged() {
		assertFalse(MarkovEngineImpl.isCliqueTableChanged(table(.5f, .5f), table(.5f, .5f), MARGIN));
		float[] noisy = uniform(490);
		for (int i = 0; i < noisy.length; i++) {
			noisy[i] += (i % 2 == 0 ? 1e-7f : -1e-7f);
		}
		assertFalse(MarkovEngineImpl.isCliqueTableChanged(table(uniform(490)), table(noisy), MARGIN));
	}

	/** A change of one big cell is found, as the old per-cell test found it. */
	@Test
	public void aChangeOfOneCellIsFound() {
		assertTrue(MarkovEngineImpl.isCliqueTableChanged(table(.5f, .5f), table(.7f, .3f), MARGIN));
	}

	/**
	 * The case of #824: 490 cells of about 0.002, where a trade moves every cell by less than the margin.
	 * The old test, which looked only at the largest single cell, said nothing changed.
	 */
	@Test
	public void manySmallChangesOfALargeCliqueAreFound() {
		float[] before = uniform(490);
		float[] after = uniform(490);
		for (int i = 0; i < after.length; i++) {
			after[i] *= (i % 2 == 0 ? 1.4f : 0.6f);	// P from 0.5 to 0.7 in half of the cells, to 0.3 in the other half
		}
		float largestCellChange = 0;
		for (int i = 0; i < after.length; i++) {
			largestCellChange = Math.max(largestCellChange, Math.abs(after[i] - before[i]));
		}
		assertTrue("every single cell moves by less than the margin", largestCellChange < MARGIN);
		assertTrue(MarkovEngineImpl.isCliqueTableChanged(table(before), table(after), MARGIN));
	}
}
