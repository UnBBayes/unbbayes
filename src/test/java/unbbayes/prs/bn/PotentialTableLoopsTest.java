package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.prs.Node;

/**
 * The loops that sum a variable out of a table and multiply two tables give, bit for bit, what the recursive code they
 * replaced gave (#2684). The recursions are kept here as the reference. Every propagation in a junction tree is made of these
 * two operations, so a different last bit would move posteriors everywhere.
 */
public class PotentialTableLoopsTest {

	private static final int ROUNDS = 400;

	@Test
	public void sumMatchesTheRecursionBitForBit() {
		Random random = new Random(2684);
		for (int round = 0; round < ROUNDS; round++) {
			ProbabilisticTable table = randomTable(random, nodes(random, 1 + random.nextInt(6)));
			int index = random.nextInt(table.variableList.size());
			String what = "round " + round + ", variable " + index + " of " + table.variableList.size();
			float[] expected = referenceSum(table, index);
			table.sum(index);
			assertCells(what, expected, cells(table));
		}
	}

	/** An operation that is not the plain addition must still see every pair of cells, in the old order. */
	@Test
	public void anotherOperationKeepsTheGeneralCode() {
		Random random = new Random(11);
		final List<String> calls = new ArrayList<String>();
		ProbabilisticTable table = randomTable(random, nodes(random, 4));
		float[] expected = referenceMax(table, 2);
		table.setSumOperation(new PotentialTable.ISumOperation() {
			public float operate(float a, float b) {
				calls.add(a + "," + b);
				return a > b ? a : b;
			}
		});
		int cellsBefore = table.tableSize();
		table.sum(2);
		assertCells("maximum", expected, cells(table));
		assertEquals("one call per removed cell", cellsBefore - expected.length, calls.size());
	}

	@Test
	public void productMatchesTheRecursionBitForBit() {
		Random random = new Random(1508);
		for (int round = 0; round < ROUNDS; round++) {
			List<Node> all = nodes(random, 1 + random.nextInt(6));
			ProbabilisticTable table = randomTable(random, all);
			// any subset of the variables, in any order: a separator's table is one
			List<Node> some = new ArrayList<Node>();
			for (Node node : all) {
				if (random.nextInt(3) > 0) {
					some.add(random.nextInt(some.size() + 1), node);
				}
			}
			if (some.isEmpty()) {
				some.add(all.get(0));
			}
			ProbabilisticTable other = randomTable(random, some);
			float[] expected = referenceProduct(table, other);
			table.opTab(other, PotentialTable.PRODUCT_OPERATOR);
			assertCells("round " + round + ", " + some.size() + " of " + all.size() + " variables", expected, cells(table));
		}
	}

	private static List<Node> nodes(Random random, int count) {
		List<Node> out = new ArrayList<Node>();
		for (int i = 0; i < count; i++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("n" + i);
			int states = 1 + random.nextInt(5);	// a variable of one state is legal
			for (int s = 0; s < states; s++) {
				node.appendState("s" + s);
			}
			out.add(node);
		}
		return out;
	}

	/** Values over many magnitudes, so that the order of the additions shows in the last bits; and some special ones. */
	private static ProbabilisticTable randomTable(Random random, List<Node> variables) {
		ProbabilisticTable table = new ProbabilisticTable();
		for (Node node : variables) {
			table.addVariable(node);
		}
		for (int i = 0; i < table.tableSize(); i++) {
			float value = (float) (random.nextDouble() * Math.pow(10, random.nextInt(12) - 8));
			int special = random.nextInt(60);
			table.setValue(i, special == 0 ? 0f : special == 1 ? -0f : special == 2 ? Float.MIN_VALUE
					: special == 3 ? Float.POSITIVE_INFINITY : special == 4 ? Float.NaN : value);
		}
		table.computeFactors();
		return table;
	}

	private static float[] cells(PotentialTable table) {
		float[] out = new float[table.tableSize()];
		System.arraycopy(table.dataPT.data, 0, out, 0, out.length);
		return out;
	}

	private static void assertCells(String what, float[] expected, float[] actual) {
		assertEquals(what + ": number of cells", expected.length, actual.length);
		for (int i = 0; i < expected.length; i++) {
			assertEquals(what + ": cell " + i + " (" + expected[i] + " and " + actual[i] + ")", Float.floatToIntBits(expected[i]),
					Float.floatToIntBits(actual[i]));
		}
	}

	// ---- the code before #2684

	private static float[] referenceSum(PotentialTable table, int index) {
		return reduce(table, index, false);
	}

	private static float[] referenceMax(PotentialTable table, int index) {
		return reduce(table, index, true);
	}

	private static float[] reduce(PotentialTable table, int index, boolean max) {
		float[] data = cells(table);
		boolean[] removed = new boolean[data.length];
		reduce(table, table.variableList.size() - 1, index, 0, 0, data, removed, max);
		int kept = 0;
		for (int i = 0; i < data.length; i++) {
			if (!removed[i]) {
				data[kept++] = data[i];
			}
		}
		float[] out = new float[kept];
		System.arraycopy(data, 0, out, 0, kept);
		return out;
	}

	private static void reduce(PotentialTable table, int control, int index, int coord, int base, float[] data, boolean[] removed,
			boolean max) {
		if (control == -1) {
			float a = data[coord - base];
			float b = data[coord];
			data[coord - base] = max ? (a > b ? a : b) : a + b;
			removed[coord] = true;
			return;
		}
		int factor = table.factorsPT[control];
		for (int i = table.variableList.get(control).getStatesSize() - 1; i >= (control == index ? 1 : 0); i--) {
			reduce(table, control - 1, index, coord + i * factor, control == index ? i * factor : base, data, removed, max);
		}
	}

	private static float[] referenceProduct(PotentialTable table, PotentialTable other) {
		float[] data = cells(table);
		product(table, other, 0, 0, 0, data);
		return data;
	}

	private static void product(PotentialTable table, PotentialTable other, int c, int linearA, int linearB, float[] data) {
		if (c >= table.variableList.size()) {
			data[linearA] *= other.getValue(linearB);
			return;
		}
		int position = other.variableList.indexOf(table.variableList.get(c));
		int step = position == -1 ? 0 : other.factorsPT[position];
		for (int i = table.variableList.get(c).getStatesSize() - 1; i >= 0; i--) {
			product(table, other, c + 1, linearA + i * table.factorsPT[c], linearB + i * step, data);
		}
	}
}
