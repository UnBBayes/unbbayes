package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.io.IOException;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Where the Open and Save windows start (#2905): never at the root of the disk or inside the desktop app. */
public class FileHistoryControllerTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File home;
	private File work;
	private String root;

	@Before
	public void makeFolders() throws IOException {
		home = folder.newFolder("home");
		work = folder.newFolder("work");
		File top = home.getAbsoluteFile();
		while (top.getParentFile() != null) {
			top = top.getParentFile();
		}
		root = top.getPath(); // "/", or a drive such as C:\ on Windows
	}

	private File documents() {
		File documents = new File(home, "Documents");
		documents.mkdir();
		return documents;
	}

	/** The issue's case: macOS starts the desktop app with user.dir at the root of the disk. */
	@Test
	public void theDesktopAppStartsInDocuments() {
		File documents = documents();
		assertEquals(documents, FileHistoryController.getStartDirectory(root, home.getPath(), true));
	}

	/** Windows starts it in the app's own folder, which is not a place for the user's files. */
	@Test
	public void theDesktopAppNeverStartsInItsWorkingFolder() {
		File documents = documents();
		assertEquals(documents, FileHistoryController.getStartDirectory(work.getPath(), home.getPath(), true));
	}

	/** A Linux home in another language may have no folder named Documents. */
	@Test
	public void withoutDocumentsItStartsInTheHomeFolder() {
		assertEquals(home, FileHistoryController.getStartDirectory(root, home.getPath(), true));
	}

	/** The ZIP keeps starting in its working folder. */
	@Test
	public void theZipStartsInItsWorkingFolder() {
		documents();
		assertEquals(work, FileHistoryController.getStartDirectory(work.getPath(), home.getPath(), false));
	}

	/** The root of the disk is never taken, not even for the ZIP. */
	@Test
	public void theZipNeverStartsAtTheRoot() {
		File documents = documents();
		assertEquals(documents, FileHistoryController.getStartDirectory(root, home.getPath(), false));
	}

	/** Unknown or missing folders still give a folder to start in. */
	@Test
	public void unknownFoldersGiveTheSystemsDefault() {
		assertNotNull(FileHistoryController.getStartDirectory(null, null, true));
		String missing = new File(work, "missing").getPath();
		assertNotNull(FileHistoryController.getStartDirectory(missing, missing, false));
	}

	/** The folder the user went to is remembered; a file or a deleted folder gives the nearest folder above it. */
	@Test
	public void theLastFolderIsRemembered() throws IOException {
		FileHistoryController controller = new FileHistoryController();
		controller.setCurrentDirectory(work);
		assertEquals(work, controller.getCurrentDirectory());
		File file = new File(home, "asia.net");
		file.createNewFile();
		controller.setCurrentDirectory(file);
		assertEquals(home, controller.getCurrentDirectory());
		controller.setCurrentDirectory(new File(work, "deleted"));
		assertEquals(work, controller.getCurrentDirectory());
		controller.setCurrentDirectory(null);
		assertNotNull(controller.getCurrentDirectory());
	}
}
