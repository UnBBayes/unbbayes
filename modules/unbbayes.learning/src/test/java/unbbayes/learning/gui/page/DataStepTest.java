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

	private File file(String text) throws IOException {
		File file = folder.newFile("data.txt");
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
		DataStep step = new DataStep(words, file("A,B\nyes,no\nno,-99\n?,yes\n"));
		assertNull(step.problem());
		assertEquals("3 rows, 2 columns", step.line());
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
		DataStep step = new DataStep(words, file("A,count\nyes,3\nno,4\n"));
		assertEquals("7 rows, 1 column", step.line());
		assertEquals(true, find(step.component(), "countsRows", JCheckBox.class).isSelected());
		assertEquals("count", find(step.component(), "countColumn", JComboBox.class).getSelectedItem());

		find(step.component(), "countsRows", JCheckBox.class).doClick();

		assertEquals("2 rows, 2 columns", step.line());
	}

	@Test
	public void anErrorStaysOnThePageWithItsLine() throws Exception {
		DataStep step = new DataStep(words, file("A,B\nyes,no\nyes\n"));
		assertEquals("Line 3 has 1 value, but there are 2 columns.", step.problem());
		assertNull(step.request());
		assertEquals("Not read", step.line());
	}
}
