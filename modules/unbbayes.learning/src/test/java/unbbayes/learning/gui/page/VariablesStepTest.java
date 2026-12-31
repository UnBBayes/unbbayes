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

		assertEquals("Too many different numbers: 12", table.getValueAt(0, 4));
		assertEquals("Every row is different", table.getValueAt(1, 4));
		assertEquals("Has only one state", table.getValueAt(2, 4));
		assertEquals("Only 1 row with yes", table.getValueAt(3, 4));
		assertEquals("only the last starts ticked", Arrays.asList("smoker"), step.getVariables());
		assertEquals("numbers can't be learned", false, table.isCellEditable(0, 0));
		assertEquals("1 of 4 variables", step.line());
		assertEquals("1 of 4 variables will be learned.", step.status());
		assertEquals(false, step.hasChanges());
		assertEquals("yes 8.3%, no 91.7%", table.getValueAt(3, 3).toString());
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
