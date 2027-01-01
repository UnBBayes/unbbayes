package unbbayes.learning.gui.page;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTextField;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Step 1 reads the file, says what it read, and keeps an error on the page (#3134). */
public class DataStepTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final ResourceBundle words = ResourceBundle.getBundle(PageResources.class.getName(), Locale.ENGLISH,
			PageResources.class.getClassLoader());

	private int files;

	private File file(String text) throws IOException {
		File file = folder.newFile("data" + files++ + ".txt");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static <T extends Component> T find(Component in, String name, Class<T> type) {
		if (name.equals(in.getName()) && type.isInstance(in)) {
			return type.cast(in);
		}
		if (in instanceof Container) {
			for (Component child : ((Container) in).getComponents()) {
				T found = find(child, name, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void theFileIsReadAgainWhenACodeMeansMissing() throws Exception {
		DataStep step = new DataStep(words, file("A,B\nyes,no\nno,-99\n?,yes\n"), null);
		assertNull(step.problem());
		assertEquals("3 rows, 2 variables", step.line());
		assertEquals(0, step.data().getMissingCount("B"));

		JTextField codes = find(step.component(), "missingCodes", JTextField.class);
		codes.setText("-99");
		codes.postActionEvent();

		assertEquals(1, step.data().getMissingCount("B"));
		assertEquals(1, step.data().getMissingCount("A"));
		assertNull(find(step.component(), "dataRows", JTable.class).getValueAt(1, 1));
		assertNotNull(step.request());
	}

	@Test
	public void aColumnNamedCountCountsTheRows() throws Exception {
		DataStep step = new DataStep(words, file("A,count\nyes,3\nno,4\n"), null);
		assertEquals("7 rows, 1 variable", step.line());
		assertEquals(true, find(step.component(), "countsRows", JCheckBox.class).isSelected());
		assertEquals("count", find(step.component(), "countColumn", JComboBox.class).getSelectedItem());

		find(step.component(), "countsRows", JCheckBox.class).doClick();

		assertEquals("2 rows, 2 variables", step.line());
	}

	@Test
	public void aFileWithSemicolonsIsReadByThem() throws Exception {
		DataStep step = new DataStep(words, file("a,b;c\n1,2;3\n"), null);
		assertEquals("the comma wins, as before", "1 row, 2 variables", step.line());

		step = new DataStep(words, file("a;b;c\nu;x;y\n"), null);
		assertEquals("1 row, 3 variables", step.line());
		assertEquals(false, step.hasChanges());
	}

	@Test
	public void theCountColumnIsFoundAgainAfterAChangeOfShape() throws Exception {
		DataStep step = new DataStep(words, file("A,count\nyes,3\nno,4\n"), null);

		find(step.component(), "firstRowHasNames", JCheckBox.class).doClick();

		assertNull("no error: the names are a row now, and the box goes off", step.problem());
		assertEquals(false, find(step.component(), "countsRows", JCheckBox.class).isSelected());
		assertEquals(true, step.hasChanges());
		step.kept();
		assertEquals("the opened network has it", false, step.hasChanges());
		step.lost();
		assertEquals("closed without saving", true, step.hasChanges());
	}

	@Test
	public void aColumnThatCannotCountKeepsTheTable() throws Exception {
		DataStep step = new DataStep(words, file("A,B\nyes,2\nno,x\n"), null);

		find(step.component(), "countsRows", JCheckBox.class).doClick();

		assertEquals("the status line says why, and the step isn't done", "Line 3: x isn't a count of rows.",
				step.problem());
		assertNull(step.request());
		assertEquals("the table stays", "2 rows, 2 variables", step.line());
	}

	@Test
	public void oneColumnIsAskedAboutInTheStatusLineToo() throws Exception {
		DataStep step = new DataStep(words, file("a\nyes\n"), null);

		assertEquals("Only one column came out. Is the separator right?", step.status());
		assertNull("it doesn't stop the step", step.problem());
	}

	@Test
	public void afterAFailedReadTheBoxKeepsTheSeparatorTheFileWasReadBy() throws Exception {
		DataStep step = new DataStep(words, file("a;b;c\n1;2;3\n1;2\n"), null);
		assertEquals(1, find(step.component(), "separator", JComboBox.class).getSelectedIndex());

		JTextField codes = find(step.component(), "missingCodes", JTextField.class);
		codes.setText("-99");
		codes.postActionEvent();

		assertNotNull("still read by semicolons, so still wrong", step.problem());
		assertNull(step.request());
	}

	@Test
	public void enterInAnUntouchedBoxIsNoChange() throws Exception {
		DataStep step = new DataStep(words, file("A,B\nyes,no\n"), null);

		find(step.component(), "missingCodes", JTextField.class).postActionEvent();

		assertEquals(false, step.hasChanges());
	}

	@Test
	public void anErrorStaysOnThePageWithItsLine() throws Exception {
		DataStep step = new DataStep(words, file("A,B\nyes,no\nyes\n"), null);
		assertEquals("Line 3 has 1 value, but there are 2 columns.", step.problem());
		assertNull(step.request());
		assertEquals("Not read", step.line());
	}
}
