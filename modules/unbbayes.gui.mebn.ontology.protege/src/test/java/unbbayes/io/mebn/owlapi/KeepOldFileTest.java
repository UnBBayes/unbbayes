package unbbayes.io.mebn.owlapi;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.util.Locale;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** What a real disk doesn't do on request: the copy of the old file doesn't fit on it (#3767). */
public class KeepOldFileTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private final Locale locale = Locale.getDefault();

	@After
	public void restoreLocale() {
		Locale.setDefault(locale);
	}

	/** Half a copy must not replace the old file, and the message names the system's reason in both languages. */
	@Test
	public void aCopyThatDoesNotFitKeepsTheOldFile() throws Exception {
		File file = temporary.newFile("My.owl");
		Files.write(file.toPath(), new byte[] { 1, 2, 3 });
		for (String[] language : new String[][] { { "en", "My.owl could not be written. The system says: " },
				{ "pt", "My.owl n\u00e3o p\u00f4de ser gravado. O sistema informa: " } }) {
			Locale.setDefault(new Locale(language[0]));
			try {
				KeepOldFile.restoreIfFails(file, () -> fail("the old file is not safe"), (from, to) -> {
					Files.write(to, new byte[] { 1 });
					throw new FileSystemException(from.toString(), to.toString(), "No space left on device");
				});
				fail("the disk is full");
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains(language[1] + "No space left on device."));
			}
			assertArrayEquals(new byte[] { 1, 2, 3 }, Files.readAllBytes(file.toPath()));
			assertEquals(1, temporary.getRoot().list().length);
		}
	}
}
