package unbbayes.prs.id;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTable;

/**
 * Taking a decision out of a table goes through the cells once (#3531). Before, each cell that was dropped moved all the cells after
 * it. The numbers are compared with a plain loop over the states of all variables.
 */
public class DecisionRemovalTest {

	/** An open decision leaves the largest number of a utility table; one that is made leaves the numbers of its option. */
	@Test
	public void theNumbersAreThoseOfAPlainLoop() {
		Random random = new Random(3531);
		for (int run = 0; run < 2000; run++) {
			DecisionNode[] variables = new DecisionNode[1 + random.nextInt(5)];
			boolean isUtility = random.nextBoolean();
			PotentialTable table = isUtility ? new UtilityTable() : new ProbabilisticTable();
			for (int i = 0; i < variables.length; i++) {
				variables[i] = new DecisionNode();
				variables[i].setName("D" + i);
				for (int k = 1 + random.nextInt(4); k > 0; k--) {
					variables[i].appendState("s" + k);
				}
				table.addVariable(variables[i]);
			}
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, random.nextInt(5) == 0 ? 0 : random.nextFloat() * 20 - 10);
			}
			int removed = random.nextInt(variables.length);
			boolean isMade = !isUtility || random.nextBoolean(); // a probability table takes the average over an open decision
			if (isMade) {
				variables[removed].addFinding(random.nextInt(variables[removed].getStatesSize()));
			}
			float[] expected = remove(table, variables, removed, isMade);
			table.removeVariable(variables[removed]);
			assertEquals(variables.length - 1, table.variableCount());
			assertArrayEquals("run " + run, expected, Arrays.copyOf(table.getValues(), table.tableSize()), 0);
		}
	}

	private static float[] remove(PotentialTable table, DecisionNode[] variables, int removed, boolean isMade) {
		float[] left = new float[table.tableSize() / variables[removed].getStatesSize()];
		Arrays.fill(left, Float.NEGATIVE_INFINITY);
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int rest = cell;
			int target = 0;
			int factor = 1;
			int state = 0;
			for (int i = 0; i < variables.length; i++) { // the first variable changes fastest
				int size = variables[i].getStatesSize();
				if (i == removed) {
					state = rest % size;
				} else {
					target += factor * (rest % size);
					factor *= size;
				}
				rest /= size;
			}
			if (!isMade || state == variables[removed].getEvidence()) {
				left[target] = Math.max(left[target], table.getValue(cell));
			}
		}
		return left;
	}
}
