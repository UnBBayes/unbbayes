package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * UnBMiner's file windows share the folder of File &gt; Open (#3002).
 */
public class FileControllerTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private File before;

	/** Both cores keep the folder in Swing classes, and core 4.50.0's needs a display. */
	@Before
	public void keepFolder() {
		assumeFalse("a file window needs a display", GraphicsEnvironment.isHeadless());
		before = FileHistoryController.getInstance().getCurrentDirectory();
	}

	@After
	public void restoreFolder() {
		if (before != null) {
			FileHistoryController.getInstance().setCurrentDirectory(before);
		}
	}

	/** UnBMiner starts where File &gt; Open is, and File &gt; Open follows UnBMiner. */
	@Test
	public void testSharesTheFolderOfFileOpen() throws IOException {
		// canonical paths: on macOS the temporary folder is behind a symbolic link
		File first = folder.newFolder("first").getCanonicalFile();
		File second = folder.newFolder("second").getCanonicalFile();

		FileHistoryController.getInstance().setCurrentDirectory(first);
		assertEquals(first, FileController.getInstance().getCurrentDirectory().getCanonicalFile());

		FileController.getInstance().setCurrentDirectory(second);
		assertEquals(second, FileHistoryController.getInstance().getCurrentDirectory().getCanonicalFile());
	}
}
