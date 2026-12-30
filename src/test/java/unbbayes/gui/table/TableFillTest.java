package unbbayes.gui.table;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/** The three entries of the menu <i>Fill</i> (#2987): when each is off, what its line says, and what it does. */
public class TableFillTest {

	private final ResourceBundle words = new GuiResources();
	private Locale before;

	@Before
	public void setUp() {
		before = Locale.getDefault();
		Locale.setDefault(Locale.US);
	}

	@After
	public void tearDown() {
		Locale.setDefault(before);
	}

	/** @return the table of a node without parents whose columns are those given: one, or one per state of a parent */
	private static PotentialTable table(float[]... columns) {
		ProbabilisticNode node = node("N", columns[0].length);
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		if (columns.length > 1) {
			table.addVariable(node("P", columns.length));
		}
		for (int c = 0; c < columns.length; c++) {
			for (int s = 0; s < columns[c].length; s++) {
				table.setValue(c * columns[c].length + s, columns[c][s]);
			}
		}
		return table;
	}

	private static ProbabilisticNode node(String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		return node;
	}

	private static void assertValues(PotentialTable table, double... values) {
		for (int i = 0; i < values.length; i++) {
			assertEquals("cell " + i, values[i], table.getValue(i), 1e-6);
		}
	}

	@Test
	public void sharesWhatIsLeftAmongTheZerosOfTheColumnThatLacksIt() {
		PotentialTable table = table(new float[] { 0.3f, 0, 0 }, new float[] { 0.3333f, 0.3333f, 0.3333f });
		assertNull(TableFill.SHARE.offReason(table, words));
		assertEquals("Column 1 becomes 0.3, 0.35, 0.35.", TableFill.SHARE.describe(table, words));

		TableFill.SHARE.apply(table);

		assertValues(table, 0.3, 0.35, 0.35, 0.3333, 0.3333, 0.3333);
	}

	@Test
	public void leavesAColumnWithMoreThan1Alone() {
		PotentialTable table = table(new float[] { 0.8f, 0.7f, 0 });
		assertEquals("No column has zeros to fill.", TableFill.SHARE.offReason(table, words));

		TableFill.SHARE.apply(table);

		assertValues(table, 0.8, 0.7, 0);
	}

	@Test
	public void saysHowManyColumnsChangeAndNamesTheColumnOfManyStates() {
		assertEquals("Fills 3 zeros in 2 columns.", TableFill.SHARE.describe(table(new float[] { 0.5f, 0 }, new float[] { 0, 0 }), words));
		assertEquals("Fills 6 zeros in column 1.",
				TableFill.SHARE.describe(table(new float[] { 0.5f, 0, 0, 0, 0, 0, 0 }), words));
	}

	@Test
	public void sharesALittleThatIsLeftAndKeepsASmallNumberThatWasTyped() {
		PotentialTable little = table(new float[] { 0.999f, 0 });
		assertNull(TableFill.SHARE.offReason(little, words));
		TableFill.SHARE.apply(little);
		assertEquals(0.001, little.getValue(1), 1e-6);

		PotentialTable small = table(new float[] { 5e-7f, 0.6f, 0 });
		TableFill.SHARE.apply(small);
		assertEquals(5e-7f, small.getValue(0), 0);
		assertValues(small, 0, 0.6, 0.4);
	}

	@Test
	public void showsEnoughDigitsForASmallShareAndForWhatIsNearlyAll() {
		assertEquals("Column 1 becomes 0.99999, 1E-5.",
				TableFill.SHARE.describe(table(new float[] { 0.99999f, 0 }), words));
	}

	@Test
	public void partsTheNumbersWithASemicolonWhereTheCommaIsTheDecimalMark() {
		Locale.setDefault(Locale.forLanguageTag("pt-BR"));
		assertEquals("Column 1 becomes 0,3; 0,35; 0,35.", TableFill.SHARE.describe(table(new float[] { 0.3f, 0, 0 }), words));
	}

	@Test
	public void makesEveryColumnAddUpTo1() {
		PotentialTable table = table(new float[] { 1, 3 }, new float[] { 0, 0 });
		assertNull(TableFill.ADD_UP.offReason(table, words));

		TableFill.ADD_UP.apply(table);

		assertValues(table, 0.25, 0.75, 0.5, 0.5);
		assertEquals("Every column adds up to 1 already.", TableFill.ADD_UP.offReason(table, words));
	}

	@Test
	public void asksForAColumnWithANumberBelowZeroToBeCorrectedFirst() {
		PotentialTable table = table(new float[] { 0.5f, 0 }, new float[] { 1.5f, -0.5f });
		assertEquals("Correct column 2 first.", TableFill.ADD_UP.offReason(table, words));
		assertEquals("Correct column 2 first.", TableFill.SHARE.offReason(table, words));
		assertNull(TableFill.SAME.offReason(table, words));

		TableFill.ADD_UP.apply(table);
		TableFill.SHARE.apply(table);
		assertValues(table, 0.5, 0, 1.5, -0.5);

		assertEquals("Replaces all numbers with 0.5.", TableFill.SAME.describe(table, words));
		TableFill.SAME.apply(table);
		assertValues(table, 0.5, 0.5, 0.5, 0.5);
	}
}
