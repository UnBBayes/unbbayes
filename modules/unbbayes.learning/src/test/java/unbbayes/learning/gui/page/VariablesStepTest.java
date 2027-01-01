package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JTable;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.api.LearningData;
import unbbayes.learning.api.LearningRequest;

/** Step 2 of <i>Learn a network</i> (#3134): what each column says, and which ones are learned. */
public class VariablesStepTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH);
	private LearningData data;
	private int files;

	private void read(String text) throws IOException {
		File file = folder.newFile("data" + files++ + ".txt");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		data = LearningData.read(file);
	}

	private VariablesStep step() {
		return new VariablesStep(words, () -> data, () -> LearningRequest.of(data));
	}

	private static JTable table(VariablesStep step) {
		return (JTable) find(step.component(), "variableRows");
	}

	private static java.awt.Component find(java.awt.Component in, String name) {
		if (name.equals(in.getName())) {
			return in;
		}
		if (in instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) in).getComponents()) {
				java.awt.Component found = find(child, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Twelve rows: a number that differs in each, a name that does too, one state, and a rare one. */
	private static String columns() {
		StringBuilder text = new StringBuilder("age,id,same,smoker\n");
		for (int row = 0; row < 12; row++) {
			text.append(20 + row).append(",n").append(row).append(",x,").append(row == 0 ? "yes" : "no").append('\n');
		}
		return text.toString();
	}

	@Test
	public void eachColumnSaysTheFirstThingThatApplies() throws Exception {
		read(columns());
		VariablesStep step = step();
		JTable table = table(step);

		assertEquals("Many numbers: 12", table.getValueAt(0, 4));
		assertEquals("Every row is different", table.getValueAt(1, 4));
		assertEquals("Has only one state", table.getValueAt(2, 4));
		assertEquals("Only 1 row with yes", table.getValueAt(3, 4));
		assertEquals("only the last starts ticked", Arrays.asList("smoker"), step.getVariables());
		assertEquals("numbers can still be ticked", true, table.isCellEditable(0, 0));
		assertEquals("1 of 4 variables", step.line());
		assertEquals("1 of 4 variables will be learned.", step.status());
		assertEquals(false, step.hasChanges());
		assertEquals("yes 8.3%, no 91.7%", table.getValueAt(3, 3).toString());
	}

	private static String sentence(VariablesStep step, int row) {
		table(step).setRowSelectionInterval(row, row);
		javax.swing.text.JTextComponent note = (javax.swing.text.JTextComponent) find(step.component(), "variableNote");
		return note == null ? null : note.getText();
	}

	@Test
	public void withMoreStatesThanThePanelListsTheSentenceStandsAboveThem() throws Exception {
		StringBuilder file = new StringBuilder("many\n");
		for (int i = 0; i < 13; i++) {
			file.append("s").append(i).append('\n');
		}
		read(file.toString());
		VariablesStep step = step();
		sentence(step, 0); // selects the column

		java.awt.Component note = find(step.component(), "variableNote");

		assertEquals("right after the name", 1, note.getParent().getComponentZOrder(note));
	}

	@Test
	public void aColumnThatCannotBeUsedIsOffAndSaysWhy() throws Exception {
		read("empty,smoker\n?,yes\n?,no\n");
		VariablesStep step = step();
		JTable table = table(step);

		((javax.swing.JButton) find(step.component(), "selectAll")).doClick();

		assertEquals(Arrays.asList("smoker"), step.getVariables());
		assertEquals(false, table.isCellEditable(0, 0));
		assertEquals(false, table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0).isEnabled());
		assertEquals("No row has a value here, so there is nothing to learn from.", sentence(step, 0));
	}

	@Test
	public void theRareStateSaysHowManyRowsHaveAValue() throws Exception {
		read("a,b\nyes,u\nno,v\nno,?\n");
		VariablesStep step = step();

		assertEquals("1 of the 3 rows say yes. With so few, an arc here can be missed even if it is real.",
				sentence(step, 0));
		assertEquals("1 of the 2 rows with a value say u. With so few, an arc here can be missed even if it is real.",
				sentence(step, 1));
	}

	@Test
	public void aStateIsNamedOnlyWhenItFits() throws Exception {
		read("a\nx\n");
		VariablesStep step = step();
		java.awt.FontMetrics metrics = new javax.swing.JLabel().getFontMetrics(new java.awt.Font("Dialog", 0, 12));
		java.util.List<String> states = Arrays.asList("Genoa", "Coimbra", "Aalborg", "Durham");

		assertEquals(3, step.statesThatFit(states, metrics, 1000));
		int two = 13 * 2 + metrics.stringWidth("Genoa" + "Coimbra") + 24 + metrics.stringWidth("and 2 more");
		assertEquals(2, step.statesThatFit(states, metrics, two + 2));
		assertEquals(0, step.statesThatFit(states, metrics, 20));
	}

	@Test
	public void aCountedFileIsJudgedByItsCasesNotItsLines() throws Exception {
		StringBuilder text = new StringBuilder("city,count\n");
		for (int city = 0; city < 12; city++) {
			text.append('c').append(city).append(",500\n");
		}
		read(text.toString());
		data = LearningData.from(new File(folder.getRoot(), "data0.txt")).countColumn("count").read();

		VariablesStep step = step();

		assertEquals(Arrays.asList("city"), step.getVariables());
	}

	@Test
	public void aColumnWithManyValuesHasAShortTooltip() throws Exception {
		StringBuilder text = new StringBuilder("id\n");
		for (int row = 0; row < 100; row++) {
			text.append('n').append(row).append('\n');
		}
		read(text.toString());

		String shares = table(step()).getValueAt(0, 3).toString();

		assertEquals(true, shares.endsWith(" and 70 more"));
	}

	@Test
	public void aColumnOfManyNumbersStartsUntickedAndCanBeTicked() throws Exception {
		StringBuilder text = new StringBuilder("month,smoker\n");
		for (int row = 0; row < 48; row++) {
			text.append(1 + row % 12).append(row % 3 == 0 ? ",yes\n" : ",no\n");
		}
		read(text.toString());
		VariablesStep step = step();

		assertEquals(Arrays.asList("smoker"), step.getVariables());

		((javax.swing.JButton) find(step.component(), "selectAll")).doClick();

		assertEquals(Arrays.asList("month", "smoker"), step.request().build().getVariables());
		assertEquals(true, sentence(step, 0).startsWith("Each number becomes a state of its own: 12 states."));
	}

	@Test
	public void aFileOfEmptyColumnsSaysThatNothingCanBeLearnedYet() throws Exception {
		read("a,b\n?,?\n?,?\n");

		assertEquals("No column of this file has a value.", step().problem());
		assertEquals("No column of this file has a value.", step().status());
	}

	@Test
	public void withManySmallStatesTheCommonOneKeepsItsShare() {
		long[] cases = new long[24];
		Arrays.fill(cases, 13);
		cases[23] = 700;

		java.util.List<int[]> parts = VariablesStep.bar(cases, 23, 999, 100, 2, 3);

		int[] common = parts.get(parts.size() - 1);
		assertEquals(1, common[2]);
		assertEquals(70, common[1]);
		assertEquals("it ends where the bar ends", 100, common[0] + common[1]);
	}

	@Test
	public void aFewSmallStatesAreWidenedAtTheCostOfTheWidest() {
		java.util.List<int[]> parts = VariablesStep.bar(new long[] { 1, 989, 10 }, 1, 1000, 100, 2, 3);

		assertEquals(3, parts.get(0)[1]);
		assertEquals(3, parts.get(2)[1]);
		assertEquals("they still fill the bar", 100, parts.get(2)[0] + parts.get(2)[1] + 2);
	}

	@Test(timeout = 20000)
	public void aWideFileIsReadInTimeThatGrowsWithItsCells() throws Exception {
		int wide = 3000;
		StringBuilder line = new StringBuilder("a"), names = new StringBuilder("v0");
		for (int c = 1; c < wide; c++) {
			line.append(",a");
			names.append(",v").append(c);
		}
		StringBuilder text = names.append('\n');
		for (int row = 0; row < 2000; row++) {
			text.append(line).append('\n');
		}
		read(text.toString());

		long start = System.nanoTime();
		step();

		// it took more than 5 s when each cell looked its column's name up
		assertEquals(true, System.nanoTime() - start < 3000000000L);
	}

	@Test
	public void theRequestHasTheTickedColumns() throws Exception {
		read("A,B,C\nyes,no,u\nno,yes,v\n");
		VariablesStep step = step();

		table(step).setValueAt(false, 1, 0);

		assertEquals(Arrays.asList("A", "C"), step.request().build().getVariables());
		assertEquals(true, step.hasChanges());
		step.kept();
		assertEquals("the opened network has it", false, step.hasChanges());
		table(step).setValueAt(true, 1, 0);
		assertEquals(true, step.hasChanges());
		table(step).setValueAt(false, 1, 0);
		step.lost();
		assertEquals("closed without saving", true, step.hasChanges());
	}

	@Test
	public void withNoBoxTickedTheStepSaysSo() throws Exception {
		read("A,B\nyes,no\nno,yes\n");
		VariablesStep step = step();

		((javax.swing.JButton) find(step.component(), "selectNone")).doClick();

		assertEquals("Tick at least one variable.", step.problem());
		assertNull(step.request());
		((javax.swing.JButton) find(step.component(), "selectAll")).doClick();
		assertNull(step.problem());
		assertNotNull(step.request());
	}

	@Test
	public void aChoiceStaysWithItsColumnWhenTheFileIsReadAgain() throws Exception {
		read("A,B\nyes,no\nno,yes\n");
		VariablesStep step = step();
		table(step).setValueAt(false, 1, 0);

		read("C,B,A\nu,no,yes\nv,yes,no\n");

		assertEquals(Arrays.asList("C", "A"), step.getVariables());
	}

	@Test
	public void aShareIsNeverNoneOrAllUnlessItIsExactly() {
		Locale before = Locale.getDefault();
		Locale.setDefault(Locale.US);
		try {
			assertEquals("<0.1%", VariablesStep.share(1, 100000));
			assertEquals(">99.9%", VariablesStep.share(99999, 100000));
			assertEquals("0.0%", VariablesStep.share(0, 5));
			assertEquals("100.0%", VariablesStep.share(5, 5));
		} finally {
			Locale.setDefault(before);
		}
	}
}
